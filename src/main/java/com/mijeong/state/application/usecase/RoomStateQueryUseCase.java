package com.mijeong.state.application.usecase;

import org.jspecify.annotations.Nullable;

public interface RoomStateQueryUseCase {

	/**
	 * 회의실 상태 (API-11). 일행이 아니면 NOT_FOUND를 던진다.
	 *
	 * @param since 화면이 가진 버전. 지금 버전과 같을 때만 「바뀐 것 없음」이고, 없거나 다르면 전체를 준다
	 */
	RoomStateView getState(long roomId, long userId, @Nullable Long since);
}
