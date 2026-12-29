package com.mijeong.trip.application.command;

import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * @param startTime null이면 그대로 두고, 비어 있으면 비운다
 * @param memo null이면 그대로 두고, 비어 있으면 비운다
 */
public record EditPlanItemCommand(long roomId, long userId, long itemId, @Nullable Optional<String> startTime,
		@Nullable Optional<String> memo) {
}
