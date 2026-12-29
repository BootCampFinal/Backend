package com.mijeong.trip.infrastructure.adapter;

import com.mijeong.room.application.port.TripPlanPort;
import com.mijeong.trip.application.usecase.TripPlanCommandUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** room이 여행 계획에 시키는 일을 받는다. */
@Component
@RequiredArgsConstructor
class RoomTripPlanAdapter implements TripPlanPort {

	private final TripPlanCommandUseCase tripPlanCommandUseCase;

	@Override
	public void createDefaults(long roomId) {
		tripPlanCommandUseCase.createDefaults(roomId);
	}

	@Override
	public int moveItemsAfter(long roomId, int tripDays) {
		return tripPlanCommandUseCase.moveItemsAfter(roomId, tripDays);
	}

	@Override
	public void deleteAll(long roomId) {
		tripPlanCommandUseCase.deleteAll(roomId);
	}
}
