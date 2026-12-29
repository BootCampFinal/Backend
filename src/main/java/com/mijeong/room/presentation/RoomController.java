package com.mijeong.room.presentation;

import com.mijeong.global.response.ApiResponse;
import com.mijeong.room.application.usecase.MyRoomsView;
import com.mijeong.room.application.usecase.RoomCommandUseCase;
import com.mijeong.room.application.usecase.RoomCreatedView;
import com.mijeong.room.application.usecase.RoomEditedView;
import com.mijeong.room.application.usecase.RoomQueryUseCase;
import com.mijeong.room.presentation.request.CreateRoomRequest;
import com.mijeong.room.presentation.request.DeleteRoomRequest;
import com.mijeong.room.presentation.request.EditRoomRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
class RoomController {

	private final RoomCommandUseCase roomCommandUseCase;
	private final RoomQueryUseCase roomQueryUseCase;

	/** API-07 */
	@GetMapping
	ApiResponse<MyRoomsView> getMyRooms(@AuthenticationPrincipal Long userId) {
		return ApiResponse.ok(roomQueryUseCase.getMyRooms(userId));
	}

	/** API-08 */
	@PostMapping
	ApiResponse<RoomCreatedView> createRoom(@AuthenticationPrincipal Long userId,
			@Valid @RequestBody CreateRoomRequest body) {
		return ApiResponse.ok(roomCommandUseCase.createRoom(body.toCommand(userId)));
	}

	/** API-09 */
	@PatchMapping("/{roomId}")
	ApiResponse<RoomEditedView> editRoom(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@RequestBody EditRoomRequest body) {
		return ApiResponse.ok(roomCommandUseCase.editRoom(body.toCommand(userId, roomId)));
	}

	/** API-10. 권한(403)을 입력(400)보다 먼저 확인하려고 {@code @Valid}를 쓰지 않는다. */
	@PostMapping("/{roomId}/delete")
	ApiResponse<Void> deleteRoom(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@RequestBody DeleteRoomRequest body) {
		roomCommandUseCase.deleteRoom(roomId, userId, body.name());
		return ApiResponse.ok();
	}
}
