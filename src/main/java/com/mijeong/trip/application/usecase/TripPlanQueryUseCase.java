package com.mijeong.trip.application.usecase;

public interface TripPlanQueryUseCase {

	/** 회의실의 여행 계획. 일행인지는 확인하지 않으므로 부르는 쪽이 먼저 확인한다. */
	TripPlanView getPlan(long roomId);
}
