package com.mijeong.global.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

/**
 * 소셜 로그인을 시작하면 로그인하지 않은 사람에게도 세션이 생긴다. 주소만 반복해 열어도 세션이 14일씩 쌓이지 않게, 이때 새로
 * 만든 세션은 잠깐만 둔다. 로그인에 성공하면 LoginSession이 새 세션을 만든다.
 */
class ShortLivedAuthorizationRequests implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {

	/** 카카오나 구글 화면에서 로그인을 마치기에 넉넉한 시간. */
	static final Duration LIFETIME = Duration.ofMinutes(10);

	private final HttpSessionOAuth2AuthorizationRequestRepository delegate =
			new HttpSessionOAuth2AuthorizationRequestRepository();

	@Override
	public OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
		return delegate.loadAuthorizationRequest(request);
	}

	@Override
	public void saveAuthorizationRequest(OAuth2AuthorizationRequest authorizationRequest, HttpServletRequest request,
			HttpServletResponse response) {
		delegate.saveAuthorizationRequest(authorizationRequest, request, response);
		// 이미 있던 세션은 로그인한 사람의 것일 수 있어 건드리지 않는다
		if (authorizationRequest != null && request.getSession().isNew()) {
			request.getSession().setMaxInactiveInterval((int) LIFETIME.toSeconds());
		}
	}

	@Override
	public OAuth2AuthorizationRequest removeAuthorizationRequest(HttpServletRequest request,
			HttpServletResponse response) {
		return delegate.removeAuthorizationRequest(request, response);
	}
}
