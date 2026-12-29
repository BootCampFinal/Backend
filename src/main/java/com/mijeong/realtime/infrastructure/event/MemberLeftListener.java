package com.mijeong.realtime.infrastructure.event;

import com.mijeong.realtime.application.usecase.PresenceCommandUseCase;
import com.mijeong.room.domain.event.MemberLeftEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** 되돌려질 수 있으므로 저장이 확정된 뒤에만 끊는다. */
@Slf4j
@Component
@RequiredArgsConstructor
class MemberLeftListener {

	private final PresenceCommandUseCase presenceCommandUseCase;

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void on(MemberLeftEvent event) {
		try {
			presenceCommandUseCase.disconnect(event.roomId(), event.memberId());
		} catch (RuntimeException e) {
			// 이미 저장됐으므로 끊지 못해도 요청은 성공이다
			log.error("회의실 {}을 떠난 일행 {}의 연결을 끊지 못했습니다", event.roomId(), event.memberId(), e);
		}
	}
}
