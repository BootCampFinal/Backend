package com.mijeong.trip.application.command;

import org.jspecify.annotations.Nullable;

/** @param type PUBLIC 또는 PIN */
public record AddPlaceCommand(long roomId, long userId, @Nullable String type, @Nullable Long publicPlaceId,
		@Nullable String name, @Nullable Double latitude, @Nullable Double longitude, @Nullable String description,
		@Nullable Long tagId, @Nullable Long folderId) {
}
