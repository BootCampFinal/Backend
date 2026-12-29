package com.mijeong.history.application.command;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record RecordChangeCommand(long roomId, long userId, String action, String targetType, long targetId,
		String targetName, @Nullable String field, @Nullable String oldValue, @Nullable String newValue,
		Instant changedAt) {
}
