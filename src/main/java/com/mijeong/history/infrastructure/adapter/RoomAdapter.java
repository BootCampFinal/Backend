package com.mijeong.history.infrastructure.adapter;

import com.mijeong.history.application.port.RoomPort;
import com.mijeong.room.application.usecase.RoomQueryUseCase;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component("historyRoomAdapter")
@RequiredArgsConstructor
class RoomAdapter implements RoomPort {

	private final RoomQueryUseCase roomQueryUseCase;

	@Override
	public void requireMember(long roomId, long userId) {
		roomQueryUseCase.getMemberId(roomId, userId);
	}

	@Override
	public Map<Long, Long> getMemberIds(long roomId) {
		return roomQueryUseCase.getMemberIds(roomId);
	}
}
