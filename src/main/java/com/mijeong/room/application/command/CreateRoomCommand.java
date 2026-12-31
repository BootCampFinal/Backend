package com.mijeong.room.application.command;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public record CreateRoomCommand(long userId, String name, @Nullable String description, @Nullable LocalDate startDate,
		@Nullable LocalDate endDate, @Nullable String departure, @Nullable String destination,
		@Nullable String transport) {
}
