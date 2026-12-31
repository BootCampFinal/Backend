package com.mijeong.room.presentation.request;

import com.mijeong.room.application.command.EditRoomCommand;
import java.time.LocalDate;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * 보낸 칸만 바꾼다. 칸 자체가 null이면 보내지 않은 것이고, 비어 있으면 null을 보낸 것이라 값을 비운다. 값은 권한을 확인한
 * 뒤에 본다.
 */
public record EditRoomRequest(
		@Nullable Optional<String> name,
		@Nullable Optional<String> description,
		@Nullable Optional<LocalDate> startDate,
		@Nullable Optional<LocalDate> endDate,
		@Nullable Optional<String> departure,
		@Nullable Optional<String> destination,
		@Nullable Optional<String> transport) {

	public EditRoomCommand toCommand(long userId, long roomId) {
		return new EditRoomCommand(userId, roomId, name, description, startDate, endDate, departure,
				destination, transport);
	}
}
