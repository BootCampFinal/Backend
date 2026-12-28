package com.mijeong.trip.application.usecase;

import java.util.List;
import org.jspecify.annotations.Nullable;

public record PlaceSearchView(List<SearchedPlaceView> items, boolean hasNext) {

	/** @param alreadyAdded 이 회의실에 지우지 않은 후보지로 있는지 */
	public record SearchedPlaceView(long publicPlaceId, String name, @Nullable String address, double latitude,
			double longitude, boolean alreadyAdded) {
	}
}
