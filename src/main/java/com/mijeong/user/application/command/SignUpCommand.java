package com.mijeong.user.application.command;

public record SignUpCommand(String email, String password, String nickname) {

	/** 비밀번호가 로그에 찍히지 않게 한다. */
	@Override
	public String toString() {
		return "SignUpCommand[***]";
	}
}
