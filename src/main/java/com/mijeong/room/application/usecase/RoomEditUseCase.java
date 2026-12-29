package com.mijeong.room.application.usecase;

/**
 * 회의실의 내용을 바꾸는 모든 요청이 쓴다. 한 트랜잭션에서 맨 먼저 {@link #lockForEdit}, 바꾼 뒤 마지막에
 * {@link #raiseVersion}을 한 번 부른다. 트랜잭션 없이 부르면 오류가 난다.
 */
public interface RoomEditUseCase {

	/**
	 * 회의실 줄을 잠그고 편집할 수 있는지 확인한다. 일행이 아니면 NOT_FOUND, 뷰어면 FORBIDDEN을 던진다.
	 *
	 * @return 잠근 뒤의 여행 일수. 날짜를 정하지 않았으면 0
	 */
	int lockForEdit(long roomId, long userId);

	/** 버전을 1 올리고 새 버전을 돌려준다. */
	long raiseVersion(long roomId);

	/**
	 * 이 이용자가 참여 중인 모든 회의실의 버전을 올린다 (P-13). 회의실은 번호가 작은 것부터 잠근다. 회의실을 이미 잠근
	 * 트랜잭션에서 부르면 순서가 깨지므로 부르지 않는다.
	 */
	void raiseVersionOfJoinedRooms(long userId);
}
