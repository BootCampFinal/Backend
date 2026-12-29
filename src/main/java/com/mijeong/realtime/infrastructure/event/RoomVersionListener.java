package com.mijeong.realtime.infrastructure.event;

import com.mijeong.realtime.application.usecase.PresenceCommandUseCase;
import com.mijeong.room.domain.event.RoomVersionRaisedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** 저장이 확정된 뒤에만 알린다. {@code @Async}를 붙이면 신호의 차례가 뒤바뀔 수 있다. */
@Slf4j
@Component
@RequiredArgsConstructor
class RoomVersionListener {

	private final PresenceCommandUseCase presenceCommandUseCase;

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void on(RoomVersionRaisedEvent event) {
		try {
			presenceCommandUseCase.announceVersion(event.roomId(), event.version());
		} catch (RuntimeException e) {
			// 이미 저장됐으므로 알리지 못해도 요청은 성공이다
			log.error("회의실 {}의 새 버전을 알리지 못했습니다", event.roomId(), e);
		}
	}
}
