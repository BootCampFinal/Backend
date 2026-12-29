package com.mijeong.room.presentation;

import com.mijeong.global.response.ApiResponse;
import com.mijeong.room.application.usecase.EditRequestChangedView;
import com.mijeong.room.application.usecase.MemberCommandUseCase;
import com.mijeong.room.application.usecase.MemberRemovedView;
import com.mijeong.room.application.usecase.MemberRoleChangedView;
import com.mijeong.room.presentation.request.ChangeMemberRoleRequest;
import com.mijeong.room.presentation.request.DecideEditRequestRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 권한(403)을 입력(400)보다 먼저 확인하려고 {@code @Valid}를 쓰지 않는다. */
@RestController
@RequestMapping("/api/rooms/{roomId}")
@RequiredArgsConstructor
class MemberController {

	private final MemberCommandUseCase memberCommandUseCase;

	/** API-17 */
	@PostMapping("/edit-requests")
	ApiResponse<EditRequestChangedView> requestEdit(@AuthenticationPrincipal Long userId, @PathVariable long roomId) {
		return ApiResponse.ok(memberCommandUseCase.requestEdit(roomId, userId));
	}

	/** API-18 */
	@PatchMapping("/edit-requests/{requestId}")
	ApiResponse<EditRequestChangedView> decideEditRequest(@AuthenticationPrincipal Long userId,
			@PathVariable long roomId, @PathVariable long requestId, @RequestBody DecideEditRequestRequest body) {
		return ApiResponse.ok(memberCommandUseCase.decideEditRequest(body.toCommand(roomId, userId, requestId)));
	}

	/** API-19 */
	@PatchMapping("/members/{memberId}")
	ApiResponse<MemberRoleChangedView> changeRole(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@PathVariable long memberId, @RequestBody ChangeMemberRoleRequest body) {
		return ApiResponse.ok(memberCommandUseCase.changeRole(body.toCommand(roomId, userId, memberId)));
	}

	/** API-20 */
	@DeleteMapping("/members/{memberId}")
	ApiResponse<MemberRemovedView> remove(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@PathVariable long memberId) {
		return ApiResponse.ok(memberCommandUseCase.remove(roomId, userId, memberId));
	}

	/** API-21 */
	@DeleteMapping("/members/me")
	ApiResponse<Void> leave(@AuthenticationPrincipal Long userId, @PathVariable long roomId) {
		memberCommandUseCase.leave(roomId, userId);
		return ApiResponse.ok();
	}
}
