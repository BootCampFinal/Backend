package com.mijeong.room.application.usecase;

import java.util.Map;

/** 회의실을 받는 메서드는 일행이 아니면 NOT_FOUND를 던진다. */
public interface RoomQueryUseCase {

	/** 내 회의실 목록 (API-07). */
	MyRoomsView getMyRooms(long userId);

	/** 지금 버전만 가볍게 읽는다. */
	long getVersion(long roomId, long userId);

	/** 이 회의실에서 쓰는 일행 번호. */
	long getMemberId(long roomId, long userId);

	/** 회원 번호별 일행 번호. 나가거나 내보낸 사람도 있다. 부르는 쪽이 일행인지 먼저 확인한다. */
	Map<Long, Long> getMemberIds(long roomId);

	RoomDetailView getDetail(long roomId, long userId);

	/** 바꾸지 않고 읽기만 하는 요청이 편집할 수 있는 사람인지 확인한다. 뷰어면 FORBIDDEN을 던진다. */
	void requireEditor(long roomId, long userId);
}
