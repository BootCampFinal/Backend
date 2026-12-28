package com.mijeong.user.presentation;

import com.mijeong.global.response.ApiResponse;
import com.mijeong.global.security.LoginSession;
import com.mijeong.user.application.usecase.UserCommandUseCase;
import com.mijeong.user.application.usecase.UserView;
import com.mijeong.user.presentation.request.LoginRequest;
import com.mijeong.user.presentation.request.SignUpRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
class AuthController {

	private final UserCommandUseCase userCommandUseCase;
	private final LoginSession loginSession;

	/**
	 * API-01. 가입하면 바로 로그인한 상태가 된다.
	 *
	 * <p>한계: 가입을 저장한 뒤 세션 저장이 실패하면 500이지만 가입은 되어 있다. 로그인하면 된다.
	 */
	@PostMapping("/signup")
	ApiResponse<UserView> signUp(@Valid @RequestBody SignUpRequest body, HttpServletRequest request,
			HttpServletResponse response) {
		UserView user = userCommandUseCase.signUp(body.toCommand());
		loginSession.start(user.id(), request, response);
		return ApiResponse.ok(user);
	}

	/** API-02 */
	@PostMapping("/login")
	ApiResponse<UserView> login(@Valid @RequestBody LoginRequest body, HttpServletRequest request,
			HttpServletResponse response) {
		UserView user = userCommandUseCase.login(body.toCommand());
		loginSession.start(user.id(), request, response);
		return ApiResponse.ok(user);
	}

	/** API-03 */
	@PostMapping("/logout")
	ApiResponse<Void> logout(HttpServletRequest request, HttpServletResponse response) {
		loginSession.end(request, response);
		return ApiResponse.ok();
	}
}
