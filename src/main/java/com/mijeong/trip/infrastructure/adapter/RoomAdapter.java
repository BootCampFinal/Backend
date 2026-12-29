package com.mijeong.trip.infrastructure.adapter;

import com.mijeong.room.application.usecase.RoomEditUseCase;
import com.mijeong.room.application.usecase.RoomQueryUseCase;
import com.mijeong.trip.application.port.RoomPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class RoomAdapter implements RoomPort {

	private final RoomQueryUseCase roomQueryUseCase;
	private final RoomEditUseCase roomEditUseCase;

	@Override
	public void requireEditor(long roomId, long userId) {
		roomQueryUseCase.requireEditor(roomId, userId);
	}

	@Override
	public int lockForEdit(long roomId, long userId) {
		return roomEditUseCase.lockForEdit(roomId, userId);
	}

	@Override
	public long raiseVersion(long roomId) {
		return roomEditUseCase.raiseVersion(roomId);
	}
}
