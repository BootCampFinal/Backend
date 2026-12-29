package com.mijeong.room.infrastructure.event;

import com.mijeong.room.application.usecase.RoomEditUseCase;
import com.mijeong.user.domain.event.NicknameChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** 닉네임과 버전이 어긋나지 않게 함께 저장한다. 버전을 올리지 못하면 닉네임도 바뀌지 않는다 (P-13). */
@Component
@RequiredArgsConstructor
class NicknameChangedListener {

	private final RoomEditUseCase roomEditUseCase;

	@EventListener
	void on(NicknameChangedEvent event) {
		roomEditUseCase.raiseVersionOfJoinedRooms(event.userId());
	}
}
