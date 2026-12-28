package com.mijeong.publicplace.application.usecase;

import org.jspecify.annotations.Nullable;

public interface PublicPlaceQueryUseCase {

	/**
	 * 이름으로 영업하는 곳을 찾는다. 검색어로 시작하는 이름이 먼저 나온다. 검색어나 쪽 번호가 틀리면 INVALID_INPUT을 던진다.
	 *
	 * @param page 1부터. 없으면 첫 쪽
	 */
	PublicPlacePage search(@Nullable String query, @Nullable Integer page);

	/** 없는 번호면 NOT_FOUND를 던진다. */
	PublicPlaceView get(long publicPlaceId);
}
