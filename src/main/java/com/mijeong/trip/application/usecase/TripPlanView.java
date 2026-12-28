package com.mijeong.trip.application.usecase;

import java.math.BigDecimal;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record TripPlanView(List<FolderView> folders, List<TagView> tags, List<PlaceView> places) {

	public record FolderView(long id, String name, boolean isDefault) {
	}

	public record TagView(long id, String name, String code) {
	}

	/** createdBy는 담은 이용자의 번호. */
	public record PlaceView(long id, long folderId, long tagId, String name, @Nullable String address,
			BigDecimal latitude, BigDecimal longitude, @Nullable String description, String source,
			@Nullable Long publicPlaceId, long createdBy) {
	}
}
