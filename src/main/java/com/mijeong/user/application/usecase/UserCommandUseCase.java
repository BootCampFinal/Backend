package com.mijeong.user.application.usecase;

import com.mijeong.user.application.command.LoginCommand;
import com.mijeong.user.application.command.SignUpCommand;

public interface UserCommandUseCase {

	/** 가입하기 (API-01). */
	UserView signUp(SignUpCommand command);

	/** 이메일과 비밀번호가 맞는지 확인한다 (API-02). 세션은 presentation이 시작한다. */
	UserView login(LoginCommand command);
}
