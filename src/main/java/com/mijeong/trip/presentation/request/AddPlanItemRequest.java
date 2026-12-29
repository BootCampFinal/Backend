package com.mijeong.trip.presentation.request;

import com.mijeong.trip.application.command.AddPlanItemCommand;
import org.jspecify.annotations.Nullable;

/**
 * 값은 권한을 확인한 뒤에 본다.
 *
 * @param dayNumber 없으면 날짜 미정 칸
 * @param beforeItemId 이 항목 앞에 놓는다. 없거나 그날에 없는 항목이면 맨 끝
 */
public record AddPlanItemRequest(@Nullable Long placeId, @Nullable Integer dayNumber, @Nullable Long beforeItemId) {

	public AddPlanItemCommand toCommand(long roomId, long userId) {
		return new AddPlanItemCommand(roomId, userId, placeId, dayNumber, beforeItemId);
	}
}
