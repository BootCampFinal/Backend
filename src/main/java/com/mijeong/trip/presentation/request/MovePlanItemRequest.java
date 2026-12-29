package com.mijeong.trip.presentation.request;

import com.mijeong.trip.application.command.MovePlanItemCommand;
import org.jspecify.annotations.Nullable;

/**
 * @param dayNumber 없으면 날짜 미정 칸
 * @param beforeItemId 이 항목 앞에 놓는다. 없거나 그날에 없는 항목이면 맨 끝
 */
public record MovePlanItemRequest(@Nullable Integer dayNumber, @Nullable Long beforeItemId) {

	public MovePlanItemCommand toCommand(long roomId, long userId, long itemId) {
		return new MovePlanItemCommand(roomId, userId, itemId, dayNumber, beforeItemId);
	}
}
