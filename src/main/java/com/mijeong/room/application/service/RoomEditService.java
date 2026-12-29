package com.mijeong.room.application.service;

import com.mijeong.room.application.usecase.RoomEditUseCase;
import com.mijeong.room.domain.event.RoomVersionRaisedEvent;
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
}
