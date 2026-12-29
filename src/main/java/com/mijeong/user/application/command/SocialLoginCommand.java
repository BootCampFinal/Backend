package com.mijeong.user.application.command;

import org.jspecify.annotations.Nullable;

/**
 * @param provider kakao 또는 google
 * @param providerUserId 그 서비스가 준 회원 번호
 * @param verifiedEmail 그 서비스가 확인했다고 알려 준 이메일. 없으면 null
 * @param name 소셜 계정의 이름
 */
public record SocialLoginCommand(String provider, String providerUserId, @Nullable String verifiedEmail,
		@Nullable String name) {

	/** 이메일이 로그에 찍히지 않게 한다. */
	@Override
	public String toString() {
		return "SocialLoginCommand[" + provider + "]";
	}
}
