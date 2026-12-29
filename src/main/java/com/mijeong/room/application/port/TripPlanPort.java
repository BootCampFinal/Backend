package com.mijeong.room.application.port;

/** 회의실이 여행 계획에 시키는 일. room은 trip을 모르므로 trip이 구현한다. 부른 쪽의 트랜잭션에서 함께 저장한다. */
public interface TripPlanPort {

	/** 새 회의실에 기본 폴더와 태그 5개를 넣는다 (P-01). */
	void createDefaults(long roomId);

	/** tripDays일차보다 뒤의 일정을 날짜 미정 칸 끝으로 옮기고 옮긴 수를 돌려준다. 0이면 모든 날의 일정을 옮긴다. */
	int moveItemsAfter(long roomId, int tripDays);

	/** 그 회의실의 여행 계획 자료를 숨긴 것까지 모두 지운다. 회의실을 지우기 전에 부른다 (P-04). */
	void deleteAll(long roomId);
}
