package com.mijeong.user.presentation;

import com.mijeong.global.error.BusinessException;
import com.mijeong.user.application.command.SocialLoginCommand;
import com.mijeong.user.application.usecase.UserCommandUseCase;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;

/**
 * 카카오와 구글이 알려 준 계정을 우리 이용자로 바꾼다. 로그인한 상태가 되기 전에 하므로, 가입하지 못하면 세션에 아무것도 남지
 * 않는다.
 *
 * <p>한계: 카카오나 구글이 응답하지 않을 때 기다리는 시간을 따로 정하지 않았다.
 */
@Component
@RequiredArgsConstructor
class SocialUserService implements OAuth2UserService<OAuth2UserRequest, OAuth2User> {

	static final String USER_ID = "userId";
	private static final Logger log = LoggerFactory.getLogger(SocialUserService.class);

	private final UserCommandUseCase userCommandUseCase;
	private final DefaultOAuth2UserService provider = new DefaultOAuth2UserService();

	@Override
	public OAuth2User loadUser(OAuth2UserRequest request) {
		OAuth2User account = provider.loadUser(request);
		String id = request.getClientRegistration().getRegistrationId();
		try {
			long userId = userCommandUseCase.loginWithSocial(command(id, account)).id();
			return new DefaultOAuth2User(List.of(), Map.of(USER_ID, userId), USER_ID);
		} catch (BusinessException e) {
			throw new OAuth2AuthenticationException(new OAuth2Error(e.getErrorCode().name()));
		} catch (RuntimeException e) {
			// 저장된 값이 문구에 들어 있을 수 있어 종류만 남긴다
			log.error("소셜 로그인 처리 실패: {}", e.getClass().getName());
			throw new OAuth2AuthenticationException(new OAuth2Error("server_error"));
		}
	}

	private static SocialLoginCommand command(String provider, OAuth2User account) {
		Map<String, Object> attributes = account.getAttributes();
		if (provider.equals("google")) {
			return new SocialLoginCommand(provider, account.getName(),
					isTrue(attributes, "email_verified") ? text(attributes, "email") : null, text(attributes, "name"));
		}
		Map<?, ?> kakao = map(attributes.get("kakao_account"));
		boolean verified = isTrue(kakao, "is_email_valid") && isTrue(kakao, "is_email_verified");
		return new SocialLoginCommand(provider, account.getName(), verified ? text(kakao, "email") : null,
				text(map(kakao.get("profile")), "nickname"));
	}

	private static Map<?, ?> map(@Nullable Object value) {
		return value instanceof Map<?, ?> map ? map : Map.of();
	}

	private static @Nullable String text(Map<?, ?> attributes, String key) {
		return attributes.get(key) instanceof String text ? text : null;
	}

	private static boolean isTrue(Map<?, ?> attributes, String key) {
		return Boolean.TRUE.equals(attributes.get(key));
	}
}
