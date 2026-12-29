package com.mijeong.user.domain.model;

import com.mijeong.global.error.FieldError;
import java.util.List;

/** 닉네임 규칙. 가입할 때와 바꿀 때 함께 쓴다. */
final class Nickname {

	private static final int MIN = 2;
	private static final int MAX = 10;

	private Nickname() {
	}

	static String normalize(String nickname) {
		return nickname.strip();
	}

	/** 이모지도 DB처럼 한 글자로 센다. */
	static List<FieldError> findErrors(String nickname) {
		int length = nickname.codePointCount(0, nickname.length());
		return length < MIN || length > MAX ? List.of(new FieldError("nickname", "닉네임은 2~10자입니다.")) : List.of();
	}
}
