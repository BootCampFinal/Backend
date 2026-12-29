package com.mijeong.history.presentation;

import com.mijeong.global.response.ApiResponse;
import com.mijeong.history.application.usecase.ChangePageView;
import com.mijeong.history.application.usecase.ChangeQueryUseCase;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rooms/{roomId}/changes")
@RequiredArgsConstructor
class ChangeController {

	private final ChangeQueryUseCase changeQueryUseCase;

	/** API-42 */
	@GetMapping
	ApiResponse<ChangePageView> getChanges(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@RequestParam(required = false) @Nullable Long before) {
		return ApiResponse.ok(changeQueryUseCase.getChanges(roomId, userId, before));
	}
}
