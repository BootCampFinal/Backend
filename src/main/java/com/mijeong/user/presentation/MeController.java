package com.mijeong.user.presentation;

import com.mijeong.global.response.ApiResponse;
import com.mijeong.user.application.usecase.UserQueryUseCase;
import com.mijeong.user.application.usecase.UserView;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
class MeController {

	private final UserQueryUseCase userQueryUseCase;

	/** API-05. 화면을 처음 열 때 로그인했는지 확인하는 데도 쓴다. */
	@GetMapping
	ApiResponse<UserView> getMe(@AuthenticationPrincipal Long userId) {
		return ApiResponse.ok(userQueryUseCase.getMe(userId));
	}
}
