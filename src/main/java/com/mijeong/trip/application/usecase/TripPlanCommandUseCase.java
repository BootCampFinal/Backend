package com.mijeong.trip.application.usecase;

public interface TripPlanCommandUseCase {

	/** 새 회의실에 기본 폴더와 태그 5개를 넣는다 (P-01). 회의실을 만드는 트랜잭션에서 부른다. */
	void createDefaults(long roomId);

	/**
	 * tripDays일차보다 뒤의 일정을 날짜 미정 칸 끝으로 옮기고 옮긴 수를 돌려준다. 회의실 줄을 잠근 트랜잭션에서 부른다.
	 */
	int moveItemsAfter(long roomId, int tripDays);

	/** 여행 계획의 여섯 테이블에서 그 회의실의 줄을 모두 지운다. 회의실 줄을 잠근 트랜잭션에서 부른다 (P-04). */
	void deleteAll(long roomId);
}
