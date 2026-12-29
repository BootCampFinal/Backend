package com.mijeong.publicplace.application.usecase;

public interface PublicPlaceQueryUseCase {

	/**
	 * 영업하는 곳을 이름, 지역, 종류, 가까운 순서로 찾는다 (API-22). 요청 값이 틀리면 INVALID_INPUT을 던진다.
	 */
	PublicPlacePage search(PublicPlaceSearch search);

	/** 없는 번호면 NOT_FOUND를 던진다. */
	PublicPlaceView get(long publicPlaceId);
}
