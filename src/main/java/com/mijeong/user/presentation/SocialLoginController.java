package com.mijeong.user.presentation;

import com.mijeong.global.security.FrontendAddress;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API-04의 로그인 시작은 Spring Security가 처리한다. 앱 키가 없거나 모르는 서비스라 넘어온 요청만 여기서 받아, 브라우저에
 * 오류 화면을 보여 주지 않고 로그인 화면으로 돌려보낸다.
 */
@RestController
@RequiredArgsConstructor
class SocialLoginController {

	private final FrontendAddress frontend;

	@GetMapping("/oauth2/authorization/{provider}")
	void unavailable(HttpServletResponse response) throws IOException {
		response.sendRedirect(frontend.url("/login?error=LOGIN_FAILED"));
	}
}
