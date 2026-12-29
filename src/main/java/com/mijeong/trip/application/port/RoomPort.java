package com.mijeong.trip.application.port;

/** 여행 계획이 회의실에 부탁하는 일. 일행이 아니면 NOT_FOUND, 뷰어면 FORBIDDEN을 던진다. */
public interface RoomPort {

	/** 읽기만 하는 요청에 쓴다. */
	void requireEditor(long roomId, long userId);

	/** 바꾸는 요청이 트랜잭션에서 맨 먼저 부른다. 여행 일수를 돌려준다. 날짜를 정하지 않았으면 0. */
	int lockForEdit(long roomId, long userId);

	/** 바꾼 뒤 마지막에 한 번 부른다. 새 버전을 돌려준다. */
	long raiseVersion(long roomId);
}
