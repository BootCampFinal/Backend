package com.mijeong.room.application.service;

import com.mijeong.room.application.usecase.RoomEditUseCase;
import com.mijeong.room.domain.event.RoomVersionRaisedEvent;
import com.mijeong.room.domain.model.RoomMember;
import com.mijeong.room.domain.repository.RoomMemberRepository;
import com.mijeong.room.domain.repository.RoomRepository;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * trip이 부른다. RoomCommandService는 거꾸로 trip을 부르므로, 둘을 합치면 서로를 기다려 서버가 켜지지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
class RoomEditService implements RoomEditUseCase {

	private final RoomRepository roomRepository;
	private final RoomMemberRepository roomMemberRepository;
	private final RoomAccess roomAccess;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	@Override
	public int lockForEdit(long roomId, long userId) {
		// 기다리는 동안 권한이 바뀔 수 있으므로 잠근 다음에 확인한다
		roomRepository.lock(roomId);
		roomAccess.requireEditor(roomId, userId);
		return roomRepository.findById(roomId).orElseThrow().getInfo().tripDays();
	}

	@Override
	public long raiseVersion(long roomId) {
		long version = roomRepository.raiseVersion(roomId, clock.instant());
		events.publishEvent(new RoomVersionRaisedEvent(roomId, version));
		return version;
	}

	/** 한계: 닉네임을 바꾸는 바로 그 순간에 들어간 회의실은 빠질 수 있다. 그 회의실에서는 다음에 무언가 바뀔 때 새 닉네임이 보인다. */
	@Override
	public void raiseVersionOfJoinedRooms(long userId) {
		// 버전을 올리는 UPDATE가 그 줄을 잠근다. 순서가 같아야 서로 기다리다 실패하지 않는다 (T-69)
		// 일행을 읽은 뒤에 지워진 회의실은 건너뛴다
		roomMemberRepository.findAllByUserId(userId).stream().map(RoomMember::roomId).sorted()
				.filter(roomRepository::lock)
				.forEach(this::raiseVersion);
	}
}
