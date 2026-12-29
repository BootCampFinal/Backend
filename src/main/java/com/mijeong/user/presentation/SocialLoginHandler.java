package com.mijeong.user.presentation;

import com.mijeong.global.error.ErrorCode;
import com.mijeong.global.security.FrontendAddress;
import com.mijeong.global.security.LoginSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

	private static final Logger log = LoggerFactory.getLogger(SocialLoginHandler.class);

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
		String error = exception instanceof OAuth2AuthenticationException oauth ? oauth.getError().getErrorCode()
				: exception.getClass().getSimpleName();
		boolean conflict = error.equals(ErrorCode.CONFLICT.name());
		// 키를 잘못 넣은 것 같은 원인을 서버에서 알 수 있게 남긴다. 설명 문구에는 받은 값이 섞일 수 있어 남기지 않는다
		log.warn("소셜 로그인 실패: {} {}", forLog(request.getRequestURI()), forLog(error));
		ErrorCode code = conflict ? ErrorCode.CONFLICT : ErrorCode.LOGIN_FAILED;
		response.sendRedirect(frontend.url("/login?error=" + code.name()));
	}

	/** 주소와 오류 이름은 보낸 쪽이 정할 수 있어, 로그에 가짜 줄을 만들지 못하게 거른다. */
	private static String forLog(String text) {
		String safe = text.replaceAll("[^A-Za-z0-9_/-]", "?");
		return safe.length() > 80 ? safe.substring(0, 80) : safe;
	}
}
