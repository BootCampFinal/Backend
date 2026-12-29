package com.mijeong.trip.presentation.request;

import com.mijeong.trip.application.command.EditPlanItemCommand;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * 보낸 칸만 바꾼다. 칸 자체가 null이면 보내지 않은 것이고, 비어 있으면 null을 보낸 것이라 값을 비운다. 값은 권한을 확인한
 * 뒤에 본다.
 *
 * @param startTime 「09:30」처럼 적은 한국 시각
 */
public record EditPlanItemRequest(@Nullable Optional<String> startTime, @Nullable Optional<String> memo) {

	public EditPlanItemCommand toCommand(long roomId, long userId, long itemId) {
		return new EditPlanItemCommand(roomId, userId, itemId, startTime, memo);
	}
}
