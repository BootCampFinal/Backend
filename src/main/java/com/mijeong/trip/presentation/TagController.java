package com.mijeong.trip.presentation;

import com.mijeong.global.response.ApiResponse;
import com.mijeong.trip.application.usecase.AddedView;
import com.mijeong.trip.application.usecase.TagCommandUseCase;
import com.mijeong.trip.application.usecase.TagRemovedView;
import com.mijeong.trip.presentation.request.TagNameRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rooms/{roomId}/tags")
@RequiredArgsConstructor
class TagController {

	private final TagCommandUseCase tagCommandUseCase;

	/** API-26 */
	@PostMapping
	ApiResponse<AddedView> createTag(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@RequestBody TagNameRequest body) {
		return ApiResponse.ok(tagCommandUseCase.createTag(roomId, userId, body.name()));
	}

	/** API-27 */
	@DeleteMapping("/{tagId}")
	ApiResponse<TagRemovedView> deleteTag(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@PathVariable long tagId) {
		return ApiResponse.ok(tagCommandUseCase.deleteTag(roomId, userId, tagId));
	}
}
