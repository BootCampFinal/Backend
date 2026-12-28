package com.mijeong.user.application.command;

public record LoginCommand(String email, String password) {

	/** 비밀번호가 로그에 찍히지 않게 한다. */
	@Override
	public String toString() {
		return "LoginCommand[***]";
	}
}
