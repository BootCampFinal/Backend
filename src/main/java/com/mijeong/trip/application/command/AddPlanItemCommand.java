package com.mijeong.trip.application.command;

import org.jspecify.annotations.Nullable;

/** @param dayNumber 없으면 날짜 미정 칸 */
public record AddPlanItemCommand(long roomId, long userId, @Nullable Long placeId, @Nullable Integer dayNumber,
		@Nullable Long beforeItemId) {
}
