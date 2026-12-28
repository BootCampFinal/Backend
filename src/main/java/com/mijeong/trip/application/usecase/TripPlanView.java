package com.mijeong.trip.application.usecase;

import java.util.List;

public record TripPlanView(List<FolderView> folders, List<TagView> tags) {

	public record FolderView(long id, String name, boolean isDefault) {
	}

	public record TagView(long id, String name, String code) {
	}
}
