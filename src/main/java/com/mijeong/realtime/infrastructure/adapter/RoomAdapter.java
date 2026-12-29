package com.mijeong.realtime.infrastructure.adapter;

import com.mijeong.realtime.application.port.RoomPort;
import com.mijeong.room.application.usecase.RoomQueryUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component("realtimeRoomAdapter")
@RequiredArgsConstructor
class RoomAdapter implements RoomPort {

	private final RoomQueryUseCase roomQueryUseCase;

	@Override
	public long getMemberId(long roomId, long userId) {
		return roomQueryUseCase.getMemberId(roomId, userId);
	}

	@Override
	public long getVersion(long roomId, long userId) {
		return roomQueryUseCase.getVersion(roomId, userId);
	}
}
