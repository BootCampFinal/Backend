package com.mijeong.trip.presentation;

import com.mijeong.global.response.ApiResponse;
import com.mijeong.trip.application.usecase.AddedView;
import com.mijeong.trip.application.usecase.ItineraryCommandUseCase;
import com.mijeong.trip.application.usecase.PlanItemEditedView;
import com.mijeong.trip.application.usecase.PlanItemMovedView;
import com.mijeong.trip.application.usecase.RemovedView;
import com.mijeong.trip.presentation.request.AddPlanItemRequest;
import com.mijeong.trip.presentation.request.EditPlanItemRequest;
import com.mijeong.trip.presentation.request.MovePlanItemRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rooms/{roomId}/plan-items")
@RequiredArgsConstructor
class PlanItemController {

	private final ItineraryCommandUseCase itineraryCommandUseCase;

	/** API-31 */
	@PostMapping
	ApiResponse<AddedView> addItem(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@RequestBody AddPlanItemRequest body) {
		return ApiResponse.ok(itineraryCommandUseCase.addItem(body.toCommand(roomId, userId)));
	}

	/** API-32 */
	@PatchMapping("/{itemId}")
	ApiResponse<PlanItemEditedView> editItem(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@PathVariable long itemId, @RequestBody EditPlanItemRequest body) {
		return ApiResponse.ok(itineraryCommandUseCase.editItem(body.toCommand(roomId, userId, itemId)));
	}

	/** API-34 */
	@DeleteMapping("/{itemId}")
	ApiResponse<RemovedView> removeItem(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@PathVariable long itemId) {
		return ApiResponse.ok(itineraryCommandUseCase.removeItem(roomId, userId, itemId));
	}

	/** API-33 */
	@PutMapping("/{itemId}/position")
	ApiResponse<PlanItemMovedView> moveItem(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@PathVariable long itemId, @RequestBody MovePlanItemRequest body) {
		return ApiResponse.ok(itineraryCommandUseCase.moveItem(body.toCommand(roomId, userId, itemId)));
	}
}
