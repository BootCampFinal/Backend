package com.mijeong.history.infrastructure.event;

import com.mijeong.history.application.command.RecordChangeCommand;
import com.mijeong.history.application.usecase.ChangeCommandUseCase;
import com.mijeong.room.domain.event.RoomContentChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** 내용과 같은 트랜잭션에서 적는다 (P-18, 결정 0003). */
@Component
@RequiredArgsConstructor
class RoomContentChangedListener {

	private final ChangeCommandUseCase changeCommandUseCase;

	@EventListener
	void on(RoomContentChangedEvent event) {
		changeCommandUseCase.record(new RecordChangeCommand(event.roomId(), event.userId(), "UPDATE", "ROOM",
				event.roomId(), event.roomName(), event.field(), event.oldValue(), event.newValue(), event.changedAt()));
	}
}
