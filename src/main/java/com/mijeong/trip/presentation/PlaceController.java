package com.mijeong.trip.presentation;

import com.mijeong.global.response.ApiResponse;
import com.mijeong.trip.application.usecase.AddedView;
import com.mijeong.trip.application.usecase.PlaceCommandUseCase;
import com.mijeong.trip.application.usecase.PlaceQueryUseCase;
import com.mijeong.trip.application.usecase.PlaceSearchView;
import com.mijeong.trip.application.usecase.RemovedView;
import com.mijeong.trip.presentation.request.AddPlaceRequest;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rooms/{roomId}")
@RequiredArgsConstructor
class PlaceController {

	private final PlaceQueryUseCase placeQueryUseCase;
	private final PlaceCommandUseCase placeCommandUseCase;

	/** API-22 */
	@GetMapping("/place-search")
	ApiResponse<PlaceSearchView> search(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@RequestParam(required = false) @Nullable String q, @RequestParam(required = false) @Nullable Integer page) {
		return ApiResponse.ok(placeQueryUseCase.search(roomId, userId, q, page));
	}

	/** API-23 */
	@PostMapping("/places")
	ApiResponse<AddedView> addPlace(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@RequestBody AddPlaceRequest body) {
		return ApiResponse.ok(placeCommandUseCase.addPlace(body.toCommand(roomId, userId)));
	}

	/** API-25 */
	@DeleteMapping("/places/{placeId}")
	ApiResponse<RemovedView> deletePlace(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@PathVariable long placeId) {
		return ApiResponse.ok(placeCommandUseCase.deletePlace(roomId, userId, placeId));
	}
}
