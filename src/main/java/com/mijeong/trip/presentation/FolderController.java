package com.mijeong.trip.presentation;

import com.mijeong.global.response.ApiResponse;
import com.mijeong.trip.application.usecase.AddedView;
import com.mijeong.trip.application.usecase.FolderCommandUseCase;
import com.mijeong.trip.application.usecase.FolderRenamedView;
import com.mijeong.trip.application.usecase.RemovedView;
import com.mijeong.trip.presentation.request.FolderNameRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rooms/{roomId}/folders")
@RequiredArgsConstructor
class FolderController {

	private final FolderCommandUseCase folderCommandUseCase;

	/** API-28 */
	@PostMapping
	ApiResponse<AddedView> createFolder(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@RequestBody FolderNameRequest body) {
		return ApiResponse.ok(folderCommandUseCase.createFolder(roomId, userId, body.name()));
	}

	/** API-29 */
	@PatchMapping("/{folderId}")
	ApiResponse<FolderRenamedView> renameFolder(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@PathVariable long folderId, @RequestBody FolderNameRequest body) {
		return ApiResponse.ok(folderCommandUseCase.renameFolder(roomId, userId, folderId, body.name()));
	}

	/** API-30 */
	@DeleteMapping("/{folderId}")
	ApiResponse<RemovedView> deleteFolder(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@PathVariable long folderId) {
		return ApiResponse.ok(folderCommandUseCase.deleteFolder(roomId, userId, folderId));
	}
}
