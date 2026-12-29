package com.mijeong.realtime.application.service;

import com.mijeong.realtime.application.command.EnterRoomCommand;
import com.mijeong.realtime.application.port.RoomPort;
import com.mijeong.realtime.application.port.RoomSignal;
import com.mijeong.realtime.application.port.SignalPort;
import com.mijeong.realtime.application.usecase.PresenceCommandUseCase;
import com.mijeong.realtime.application.usecase.PresenceQueryUseCase;
import com.mijeong.realtime.domain.model.RoomPresence;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 접속한 사람을 메모리에 두고 신호를 맡긴다. 신호를 맡기는 차례가 뒤바뀌지 않게 잠근 채로 맡긴다. 잠근 동안 DB를 읽거나
 * 보내기를 기다리지 않는다.
 *
 * <p>한계: 서버 한 대에서만 맞다. 두 대 이상으로 늘리면 서버끼리 신호를 전달해야 한다 (Docs 결정 0002).
 */
@Service
@RequiredArgsConstructor
class PresenceService implements PresenceCommandUseCase, PresenceQueryUseCase {

	private final RoomPort roomPort;
	private final SignalPort signalPort;

	private final Map<Long, RoomPresence> rooms = new HashMap<>();

	@Override
	public long authorize(long roomId, long userId) {
		return roomPort.getMemberId(roomId, userId);
	}

	@Override
	public void enter(EnterRoomCommand command) {
		long roomId = command.roomId();
		register(command);
		// 목록에 넣은 다음에 읽어야 그사이의 변경을 놓치지 않는다 (T-79)
		long version = roomPort.getVersion(roomId, command.userId());
		greet(command, version);
	}

	private synchronized void register(EnterRoomCommand command) {
		rooms.computeIfAbsent(command.roomId(), id -> new RoomPresence())
				.enter(command.connectionId(), command.memberId());
	}

	private synchronized void greet(EnterRoomCommand command, long version) {
		RoomPresence room = rooms.get(command.roomId());
		// 버전을 읽는 사이에 닫혔거나 내보내졌으면 알리지 않는다
		if (room == null || !room.connectionIds().contains(command.connectionId())) {
			return;
		}
		room.raiseVersion(version);
		if (room.hasUnannouncedChange()) {
			announce(room);
		} else {
			signalPort.send(List.of(command.connectionId()), toSignal(room));
		}
	}

	@Override
	public synchronized void leave(long roomId, String connectionId) {
		RoomPresence room = rooms.get(roomId);
		if (room == null) {
			return;
		}
		room.leave(connectionId);
		afterLeaving(roomId, room);
	}

	@Override
	public synchronized void disconnect(long roomId, long memberId) {
		RoomPresence room = rooms.get(roomId);
		if (room == null) {
			return;
		}
		// 여기 아직 없는 연결은 이제 버전을 읽다가 일행이 아니라서 끊긴다
		signalPort.disconnect(room.leaveAll(memberId));
		afterLeaving(roomId, room);
	}

	@Override
	public synchronized void disconnectAll(long roomId) {
		RoomPresence room = rooms.remove(roomId);
		if (room != null) {
			signalPort.disconnect(room.connectionIds());
		}
	}

	private void afterLeaving(long roomId, RoomPresence room) {
		if (room.connectionIds().isEmpty()) {
			rooms.remove(roomId);
		} else if (room.hasUnannouncedChange()) {
			announce(room);
		}
	}

	@Override
	public synchronized void announceVersion(long roomId, long version) {
		RoomPresence room = rooms.get(roomId);
		if (room != null) {
			room.raiseVersion(version);
			announce(room);
		}
	}

	@Override
	public synchronized List<Long> getOnlineMemberIds(long roomId) {
		RoomPresence room = rooms.get(roomId);
		return room == null ? List.of() : room.onlineMemberIds();
	}

	/** 회의실의 모든 연결에 알린다. */
	private void announce(RoomPresence room) {
		signalPort.send(room.connectionIds(), toSignal(room));
		room.markAnnounced();
	}

	private static RoomSignal toSignal(RoomPresence room) {
		return new RoomSignal(room.version(), room.onlineMemberIds());
	}
}
