package com.mijeong.room.presentation.request;

import com.mijeong.room.application.command.DecideEditRequestCommand;
import jakarta.validation.constraints.NotNull;

/** {@code @NotNull}은 API 문서에 필수로 적히게 하는 표시다. 실제 검사는 권한을 확인한 뒤 application이 한다. */
public record DecideEditRequestRequest(@NotNull Boolean approve) {

	public DecideEditRequestCommand toCommand(long roomId, long userId, long requestId) {
		return new DecideEditRequestCommand(roomId, userId, requestId, approve);
	}
}
