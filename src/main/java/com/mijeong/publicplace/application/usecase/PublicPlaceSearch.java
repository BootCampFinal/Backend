package com.mijeong.publicplace.application.usecase;

import org.jspecify.annotations.Nullable;

/**
 * 받은 값 그대로의 검색 요청. 검사는 UseCase가 한다. latitude와 longitude는 현재 위치라 저장하거나 로그에 남기지 않는다.
 *
 * @param page 1부터. 없으면 첫 쪽
 * @param south 보고 있는 지도의 범위. south, west, north, east는 함께 온다
 * @param latitude 현재 위치. latitude, longitude는 함께 온다
 */
public record PublicPlaceSearch(@Nullable String query, @Nullable Integer page, @Nullable Double south,
		@Nullable Double west, @Nullable Double north, @Nullable Double east, @Nullable Double latitude,
		@Nullable Double longitude) {

	/** 현재 위치가 실수로 로그에 찍히지 않게 값을 빼고 적는다. */
	@Override
	public String toString() {
		return "PublicPlaceSearch[query=" + query + ", page=" + page + "]";
	}
}
