package com.mijeong.global.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 카카오와 구글의 앱 키와 주소. 키는 환경변수로만 받는다. */
@ConfigurationProperties("mijeong.social")
record SocialLoginProperties(Client kakao, Client google) {

	record Client(String clientId, String clientSecret, String authorizationUri, String tokenUri,
			String userInfoUri) {

		boolean hasKey() {
			return !clientId.isBlank() && !clientSecret.isBlank();
		}

		/** 앱 키가 로그에 찍히지 않게 한다. */
		@Override
		public String toString() {
			return "Client[***]";
		}
	}
}
