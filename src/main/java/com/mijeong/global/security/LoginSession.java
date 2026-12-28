package com.mijeong.global.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;

/**
 * 로그인 상태를 시작하고 끝낸다. 세션에는 이용자 번호만 넣는다. Controller는 {@code @AuthenticationPrincipal Long}으로 받는다.
 *
 * <p>한계: 로그인한 지 14일이 지나면 브라우저가 쿠키를 지워서 끝난다. 서버의 세션은 마지막으로 쓴 때부터 14일 남는다.
 */
@Component
@RequiredArgsConstructor
public class LoginSession {

	private final SecurityContextRepository securityContextRepository;
	private final CsrfTokenRepository csrfTokenRepository;

	public void start(long userId, HttpServletRequest request, HttpServletResponse response) {
		// 로그인 전의 세션 번호를 이어 쓰지 않는다 (세션 고정 공격)
		invalidate(request);
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(userId, null, List.of()));
		SecurityContextHolder.setContext(context);
		securityContextRepository.saveContext(context, request, response);
		renewCsrfToken(request, response);
	}

	public void end(HttpServletRequest request, HttpServletResponse response) {
		invalidate(request);
		SecurityContextHolder.clearContext();
		renewCsrfToken(request, response);
	}

	private static void invalidate(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
	}

	private void renewCsrfToken(HttpServletRequest request, HttpServletResponse response) {
		csrfTokenRepository.saveToken(csrfTokenRepository.generateToken(request), request, response);
	}
}
