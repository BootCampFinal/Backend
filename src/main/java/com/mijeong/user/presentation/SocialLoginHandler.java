package com.mijeong.user.presentation;

import com.mijeong.global.error.ErrorCode;
import com.mijeong.global.security.FrontendAddress;
import com.mijeong.global.security.LoginSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/** 소셜 로그인이 끝나면 화면의 로그인 주소로 돌려보낸다. 보던 화면으로 가는 것은 화면이 한다. */
@Component
@RequiredArgsConstructor
class SocialLoginHandler implements AuthenticationSuccessHandler, AuthenticationFailureHandler {

	private final LoginSession loginSession;
	private final FrontendAddress frontend;

	@Override
	public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
			Authentication authentication) throws IOException {
		Long userId = ((OAuth2User) authentication.getPrincipal()).getAttribute(SocialUserService.USER_ID);
		// 이메일 로그인과 같은 모양의 로그인 상태로 바꾼다
		loginSession.start(userId, request, response);
		response.sendRedirect(frontend.url("/login"));
	}

	/** 같은 이메일로 이미 가입했으면 error=CONFLICT, 취소하거나 실패하면 error=LOGIN_FAILED를 붙인다. */
	@Override
	public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException exception) throws IOException {
		boolean conflict = exception instanceof OAuth2AuthenticationException oauth
				&& oauth.getError().getErrorCode().equals(ErrorCode.CONFLICT.name());
		ErrorCode code = conflict ? ErrorCode.CONFLICT : ErrorCode.LOGIN_FAILED;
		response.sendRedirect(frontend.url("/login?error=" + code.name()));
	}
}
