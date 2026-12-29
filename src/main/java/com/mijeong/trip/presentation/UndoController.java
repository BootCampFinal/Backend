package com.mijeong.trip.presentation;

import com.mijeong.global.response.ApiResponse;
import com.mijeong.trip.application.usecase.UndoCommandUseCase;
import com.mijeong.trip.application.usecase.UndoneView;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rooms/{roomId}/undos")
@RequiredArgsConstructor
class UndoController {

	private final UndoCommandUseCase undoCommandUseCase;

	/** API-35 */
	@PostMapping("/{undoId}")
	ApiResponse<UndoneView> undo(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@PathVariable long undoId) {
		return ApiResponse.ok(undoCommandUseCase.undo(roomId, userId, undoId));
	}
}
