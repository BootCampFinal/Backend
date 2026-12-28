package com.mijeong.trip.presentation.request;

import com.mijeong.trip.application.command.AddPlaceCommand;
import org.jspecify.annotations.Nullable;

/** 이름과 좌표를 보내도 받지 않는다. 값은 권한을 확인한 뒤에 서비스가 본다. */
public record AddPlaceRequest(
		@Nullable String type,
		@Nullable Long publicPlaceId,
		@Nullable String description,
		@Nullable Long tagId,
		@Nullable Long folderId) {

	public AddPlaceCommand toCommand(long roomId, long userId) {
		return new AddPlaceCommand(roomId, userId, type, publicPlaceId, description, tagId, folderId);
	}
}
