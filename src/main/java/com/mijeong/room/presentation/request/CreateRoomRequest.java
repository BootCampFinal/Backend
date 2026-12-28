package com.mijeong.room.presentation.request;

import com.mijeong.room.application.command.CreateRoomCommand;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/** 길이와 기간은 domain의 RoomInfo가 본다. */
public record CreateRoomRequest(
		@NotNull(message = "이름을 입력해 주세요.") String name,
		@Nullable String description,
		@Nullable LocalDate startDate,
		@Nullable LocalDate endDate) {

	public CreateRoomCommand toCommand(long userId) {
		return new CreateRoomCommand(userId, name, description, startDate, endDate);
	}
}
