package com.mijeong.user.presentation.request;

import com.mijeong.user.application.command.SignUpCommand;
import jakarta.validation.constraints.NotNull;

/** 길이와 형식은 domain의 SignUpInfo가 본다. */
public record SignUpRequest(
		@NotNull(message = "이메일을 입력해 주세요.") String email,
		@NotNull(message = "비밀번호를 입력해 주세요.") String password,
		@NotNull(message = "닉네임을 입력해 주세요.") String nickname) {

	public SignUpCommand toCommand() {
		return new SignUpCommand(email, password, nickname);
	}

	/** 비밀번호가 로그에 찍히지 않게 한다. */
	@Override
	public String toString() {
		return "SignUpRequest[***]";
	}
}
