package com.mijeong.history.infrastructure.event;

import com.mijeong.history.application.usecase.ChangeCommandUseCase;
import com.mijeong.room.domain.event.RoomDeletedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** change_logs는 rooms를 가리키는 외래 키가 없어, 회의실을 지우는 트랜잭션에서 함께 지운다 (P-19). */
@Component
@RequiredArgsConstructor
class ChangeLogCleanupListener {

	private final ChangeCommandUseCase changeCommandUseCase;

	@EventListener
	void on(RoomDeletedEvent event) {
		changeCommandUseCase.deleteAll(event.roomId());
	}
}
