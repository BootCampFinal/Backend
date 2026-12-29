package com.mijeong.history.infrastructure.adapter;

import com.mijeong.history.application.port.RoomPort;
import com.mijeong.room.application.usecase.RoomQueryUseCase;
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
}
