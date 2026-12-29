package com.mijeong.trip.application.usecase;

public interface PlaceQueryUseCase {

	/** 담을 장소를 찾는다 (API-22). */
	PlaceSearchView search(long roomId, long userId, PlaceSearch search);
}
