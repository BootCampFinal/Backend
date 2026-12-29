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
}
