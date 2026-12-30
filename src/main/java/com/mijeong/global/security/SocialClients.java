package com.mijeong.global.security;

import java.util.ArrayList;
import java.util.List;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;

/** 앱 키가 있는 소셜 로그인만 만든다. 키가 없어도 앱은 켜지고 이메일 로그인은 된다. */
final class SocialClients {

	private SocialClients() {
	}

	static List<ClientRegistration> of(SocialLoginProperties properties, FrontendAddress frontend) {
		List<ClientRegistration> clients = new ArrayList<>();
		if (properties.kakao().hasKey()) {
			// 범위를 적지 않으면 카카오는 앱 설정에 켜 둔 동의 항목을 묻는다. 켜지 않은 항목을 적으면 로그인이 막힌다
			clients.add(builder("kakao", properties.kakao(), frontend)
					.clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
					.userNameAttributeName("id")
					.build());
		}
		if (properties.google().hasKey()) {
			// openid를 빼면 카카오와 같은 방식(사용자 정보 주소)으로 읽는다
			clients.add(builder("google", properties.google(), frontend)
					.scope("profile", "email")
					.userNameAttributeName("sub")
					.build());
		}
		return clients;
	}

	private static ClientRegistration.Builder builder(String id, SocialLoginProperties.Client client,
			FrontendAddress frontend) {
		// 화면이 이 주소를 서버로 넘겨주므로, 로그인을 시작할 때와 끝날 때의 주소가 같아 쿠키가 이어진다
		return ClientRegistration.withRegistrationId(id)
				.clientId(client.clientId())
				.clientSecret(client.clientSecret())
				.authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
				.redirectUri(frontend.url("/login/oauth2/code/{registrationId}"))
				.authorizationUri(client.authorizationUri())
				.tokenUri(client.tokenUri())
				.userInfoUri(client.userInfoUri());
	}
}
