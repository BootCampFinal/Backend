package com.mijeong.trip.application.command;

import org.jspecify.annotations.Nullable;

/** @param dayNumber 없으면 날짜 미정 칸 */
public record MovePlanItemCommand(long roomId, long userId, long itemId, @Nullable Integer dayNumber,
		@Nullable Long beforeItemId) {
}
