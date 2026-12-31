package com.mijeong.room.application.command;

import java.time.LocalDate;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** 칸이 null이면 보내지 않은 것이고, 비어 있으면 null을 보낸 것이다. */
public record EditRoomCommand(long userId, long roomId, @Nullable Optional<String> name,
		@Nullable Optional<String> description, @Nullable Optional<LocalDate> startDate,
		@Nullable Optional<LocalDate> endDate, @Nullable Optional<String> departure,
		@Nullable Optional<String> destination, @Nullable Optional<String> transport) {
}
