package com.mijeong.trip.application.command;

import org.jspecify.annotations.Nullable;

/**
 * null인 칸은 바꾸지 않는다.
 *
 * @param changesDescription 설명은 지울 수 있어서, 보냈는지를 따로 받는다
 */
public record EditPlaceCommand(long roomId, long userId, long placeId, @Nullable String name,
		boolean changesDescription, @Nullable String description, @Nullable Long tagId, @Nullable Long folderId,
		@Nullable Double latitude, @Nullable Double longitude) {
}
