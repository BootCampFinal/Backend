package com.mijeong.room.application.usecase;

/** 회의실을 받는 메서드는 일행이 아니면 NOT_FOUND를 던진다. */
public interface RoomQueryUseCase {

	/** 내 회의실 목록 (API-07). */
	MyRoomsView getMyRooms(long userId);

	/** 지금 버전만 가볍게 읽는다. */
	long getVersion(long roomId, long userId);

	RoomDetailView getDetail(long roomId, long userId);
}
