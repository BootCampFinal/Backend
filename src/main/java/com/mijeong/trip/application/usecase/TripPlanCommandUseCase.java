package com.mijeong.trip.application.usecase;

public interface TripPlanCommandUseCase {

	/** 새 회의실에 기본 폴더와 태그 5개를 넣는다 (P-01). 회의실을 만드는 트랜잭션에서 부른다. */
	void createDefaults(long roomId);
}
