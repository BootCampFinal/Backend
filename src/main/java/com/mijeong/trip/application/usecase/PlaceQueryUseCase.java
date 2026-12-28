package com.mijeong.trip.application.usecase;

import org.jspecify.annotations.Nullable;

public interface PlaceQueryUseCase {

	/** 담을 장소를 이름으로 찾는다 (API-22). */
	PlaceSearchView search(long roomId, long userId, @Nullable String query, @Nullable Integer page);
}
