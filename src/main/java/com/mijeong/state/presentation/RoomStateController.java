package com.mijeong.state.presentation;

import com.mijeong.global.response.ApiResponse;
import com.mijeong.state.application.usecase.RoomStateQueryUseCase;
import com.mijeong.state.application.usecase.RoomStateView;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
class RoomStateController {

	private final RoomStateQueryUseCase roomStateQueryUseCase;

	/** API-11 */
	@GetMapping("/api/rooms/{roomId}/state")
	ApiResponse<RoomStateView> getState(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@RequestParam(required = false) @Nullable Long since) {
		return ApiResponse.ok(roomStateQueryUseCase.getState(roomId, userId, since));
	}
}
