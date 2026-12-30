package com.mijeong.user.application.usecase;

import com.mijeong.user.application.command.LoginCommand;
import com.mijeong.user.application.command.SignUpCommand;
import com.mijeong.user.application.command.SocialLoginCommand;

public interface UserCommandUseCase {

	/** 가입하기 (API-01). */
	UserView signUp(SignUpCommand command);

	/** 이메일과 비밀번호가 맞는지 확인한다 (API-02). 세션은 presentation이 시작한다. */
	UserView login(LoginCommand command);

	/**
	 * 카카오나 구글로 로그인한다 (API-04). 처음이면 가입한다. 같은 이메일로 이미 가입했으면 CONFLICT를 던진다. 세션은
	 * presentation이 시작한다.
	 */
	UserView loginWithSocial(SocialLoginCommand command);

	/** 닉네임을 바꾸고 참여 중인 모든 회의실에 알린다 (API-06). 지금과 같은 닉네임이어도 똑같이 한다. */
	UserView changeNickname(long userId, String nickname);
}
