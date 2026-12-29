package com.mijeong.global.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

/** 기본 동작은 모르는 서비스 이름이나 키가 없는 서비스에 500을 낸다. 지나가게 해서 화면으로 돌려보낸다. */
class KnownClientResolver implements OAuth2AuthorizationRequestResolver {

	private final OAuth2AuthorizationRequestResolver delegate;

	KnownClientResolver(ClientRegistrationRepository clients) {
		this.delegate = new DefaultOAuth2AuthorizationRequestResolver(clients, "/oauth2/authorization");
	}

	@Override
	public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
		try {
			return delegate.resolve(request);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	@Override
	public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String clientRegistrationId) {
		return delegate.resolve(request, clientRegistrationId);
	}
}
