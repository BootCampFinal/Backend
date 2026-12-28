package com.mijeong.user.presentation.request;

import com.mijeong.user.application.command.LoginCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

/** 비밀번호는 적은 그대로 쓰므로 공백만 있어도 받는다. */
public record LoginRequest(
		@NotBlank(message = "이메일을 입력해 주세요.") String email,
		@NotEmpty(message = "비밀번호를 입력해 주세요.") String password) {

	public LoginCommand toCommand() {
		return new LoginCommand(email, password);
	}

	/** 비밀번호가 로그에 찍히지 않게 한다. */
	@Override
	public String toString() {
		return "LoginRequest[***]";
	}
}
