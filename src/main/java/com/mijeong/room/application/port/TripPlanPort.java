package com.mijeong.room.application.port;

/** 회의실이 여행 계획에 시키는 일. room은 trip을 모르므로 trip이 구현한다. 부른 쪽의 트랜잭션에서 함께 저장한다. */
public interface TripPlanPort {

	/** 새 회의실에 기본 폴더와 태그 5개를 넣는다 (P-01). */
	void createDefaults(long roomId);
}
