package com.mijeong.history.infrastructure.event;

import com.mijeong.history.application.command.RecordChangeCommand;
import com.mijeong.history.application.usecase.ChangeCommandUseCase;
import com.mijeong.trip.domain.event.TripContentChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** 내용과 같은 트랜잭션에서 적는다 (P-18, 결정 0003). 적지 못하면 바꾸기도 저장되지 않는다. */
@Component
@RequiredArgsConstructor
class TripContentChangedListener {

	private final ChangeCommandUseCase changeCommandUseCase;

	@EventListener
	void on(TripContentChangedEvent event) {
		changeCommandUseCase.record(new RecordChangeCommand(event.roomId(), event.userId(), event.action().name(),
				event.targetType().name(), event.targetId(), event.targetName(), event.field(), event.oldValue(),
				event.newValue(), event.changedAt()));
	}
}
