package com.mijeong.user.domain.model;

import com.mijeong.global.error.FieldError;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** 닉네임 규칙. 가입할 때와 바꿀 때 함께 쓴다. */
final class Nickname {

	private static final int MIN = 2;
	private static final int MAX = 10;

	private Nickname() {
	}

	static String normalize(String nickname) {
		return nickname.strip();
	}

	/** 소셜 이름은 앞 10자만 쓴다. 없거나 2자가 안 되면 「여행자1234」 같은 임시 닉네임을 넣는다 (T-57). */
	static String fromSocialName(@Nullable String name, int number) {
		String text = name == null ? "" : normalize(name);
		if (text.codePointCount(0, text.length()) > MAX) {
			text = normalize(text.substring(0, text.offsetByCodePoints(0, MAX)));
		}
		return findErrors(text).isEmpty() ? text : "여행자%04d".formatted(number);
	}

	/** 이모지도 DB처럼 한 글자로 센다. */
	static List<FieldError> findErrors(String nickname) {
		int length = nickname.codePointCount(0, nickname.length());
		return length < MIN || length > MAX ? List.of(new FieldError("nickname", "닉네임은 2~10자입니다.")) : List.of();
	}
}
