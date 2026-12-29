package com.mijeong.trip.presentation.request;

import com.mijeong.trip.application.command.AddPlaceCommand;
import org.jspecify.annotations.Nullable;

/** 이름과 좌표는 직접 찍은 핀(PIN)에만 쓴다. 값은 권한을 확인한 뒤에 서비스가 본다. */
public record AddPlaceRequest(
		@Nullable String type,
		@Nullable Long publicPlaceId,
		@Nullable String name,
		@Nullable Double latitude,
		@Nullable Double longitude,
		@Nullable String description,
		@Nullable Long tagId,
		@Nullable Long folderId) {

	public AddPlaceCommand toCommand(long roomId, long userId) {
		return new AddPlaceCommand(roomId, userId, type, publicPlaceId, name, latitude, longitude, description, tagId,
				folderId);
	}
}
