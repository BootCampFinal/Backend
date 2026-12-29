package com.mijeong.trip.presentation.request;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.FieldError;
import com.mijeong.trip.application.command.EditPlaceCommand;
import java.util.List;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** 보낸 칸만 바꾼다. 설명은 안 보낸 것(null)과 null을 보낸 것(지우기)이 달라서 JSON 그대로 받는다. */
public record EditPlaceRequest(
		@Nullable String name,
		@Nullable JsonNode description,
		@Nullable Long tagId,
		@Nullable Long folderId,
		@Nullable Double latitude,
		@Nullable Double longitude) {

	public EditPlaceCommand toCommand(long roomId, long userId, long placeId) {
		if (description != null && !description.isNull() && !description.isString()) {
			throw BusinessException.invalidInput(List.of(new FieldError("description", "설명은 글자로 보내 주세요.")));
		}
		return new EditPlaceCommand(roomId, userId, placeId, name, description != null,
				description == null || description.isNull() ? null : description.asString(), tagId, folderId, latitude,
				longitude);
	}
}
