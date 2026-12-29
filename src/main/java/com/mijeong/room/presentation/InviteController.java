package com.mijeong.room.presentation;

import com.mijeong.global.response.ApiResponse;
import com.mijeong.room.application.command.JoinRoomCommand;
import com.mijeong.room.application.usecase.InviteCommandUseCase;
import com.mijeong.room.application.usecase.InvitePreviewView;
import com.mijeong.room.application.usecase.InviteQueryUseCase;
import com.mijeong.room.application.usecase.InviteView;
import com.mijeong.room.application.usecase.JoinedRoomView;
import com.mijeong.room.application.usecase.LinkRoleChangedView;
import com.mijeong.room.presentation.request.ChangeLinkRoleRequest;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
class InviteController {

	private final InviteCommandUseCase inviteCommandUseCase;
	private final InviteQueryUseCase inviteQueryUseCase;

	/** API-12 */
	@GetMapping("/rooms/{roomId}/invite")
	ApiResponse<InviteView> getInvite(@AuthenticationPrincipal Long userId, @PathVariable long roomId) {
		return ApiResponse.ok(inviteQueryUseCase.getInvite(roomId, userId));
	}

	/** API-13 */
	@PostMapping("/rooms/{roomId}/invite")
	ApiResponse<InviteView> createInvite(@AuthenticationPrincipal Long userId, @PathVariable long roomId) {
		return ApiResponse.ok(inviteCommandUseCase.createInvite(roomId, userId));
	}

	/** API-14. 권한(403)을 입력(400)보다 먼저 확인하려고 여기서는 {@code @Valid}를 쓰지 않는다. 값은 RoomRole이 본다. */
	@PatchMapping("/rooms/{roomId}/link-role")
	ApiResponse<LinkRoleChangedView> changeLinkRole(@AuthenticationPrincipal Long userId, @PathVariable long roomId,
			@RequestBody ChangeLinkRoleRequest body) {
		return ApiResponse.ok(inviteCommandUseCase.changeLinkRole(body.toCommand(roomId, userId)));
	}

	/** API-15. 로그인하지 않아도 부를 수 있고, 그때는 userId가 없다. */
	@GetMapping("/invites/{code}")
	ApiResponse<InvitePreviewView> preview(@AuthenticationPrincipal @Nullable Long userId, @PathVariable String code) {
		return ApiResponse.ok(inviteQueryUseCase.preview(code, userId));
	}

	/** API-16 */
	@PostMapping("/invites/{code}/join")
	ApiResponse<JoinedRoomView> join(@AuthenticationPrincipal Long userId, @PathVariable String code) {
		return ApiResponse.ok(inviteCommandUseCase.join(new JoinRoomCommand(userId, code)));
	}
}
