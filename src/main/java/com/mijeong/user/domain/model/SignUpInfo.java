package com.mijeong.user.domain.model;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.FieldError;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** 가입할 때 받은 값. 만들어졌으면 규칙을 지킨 것이다. */
public record SignUpInfo(String email, String password, String nickname) {

	private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
	private static final int EMAIL_MAX = 255;
	private static final int PASSWORD_MIN = 8;
	/** BCrypt가 받는 최대 길이. */
	private static final int PASSWORD_MAX_BYTES = 72;
	private static final int NICKNAME_MIN = 2;
	private static final int NICKNAME_MAX = 10;

	public static SignUpInfo of(String email, String password, String nickname) {
		SignUpInfo info = new SignUpInfo(normalizeEmail(email), password, nickname.strip());
		List<FieldError> errors = info.findErrors();
		if (!errors.isEmpty()) {
			throw BusinessException.invalidInput(errors);
		}
		return info;
	}

	/** 저장할 때와 찾을 때 같은 모양으로 맞춘다. */
	public static String normalizeEmail(String email) {
		return email.strip().toLowerCase(Locale.ROOT);
	}

	private List<FieldError> findErrors() {
		List<FieldError> errors = new ArrayList<>();
		if (length(email) > EMAIL_MAX) {
			errors.add(new FieldError("email", "이메일은 255자까지입니다."));
		} else if (!EMAIL.matcher(email).matches()) {
			errors.add(new FieldError("email", "이메일 형식이 아닙니다."));
		}
		if (length(password) < PASSWORD_MIN) {
			errors.add(new FieldError("password", "비밀번호는 8자 이상입니다."));
		} else if (password.getBytes(StandardCharsets.UTF_8).length > PASSWORD_MAX_BYTES) {
			errors.add(new FieldError("password", "비밀번호가 너무 깁니다. 영문과 숫자는 72자, 한글은 24자까지입니다."));
		}
		if (length(nickname) < NICKNAME_MIN || length(nickname) > NICKNAME_MAX) {
			errors.add(new FieldError("nickname", "닉네임은 2~10자입니다."));
		}
		return errors;
	}

	/** 이모지도 DB처럼 한 글자로 센다. */
	private static int length(String text) {
		return text.codePointCount(0, text.length());
	}

	/** 비밀번호가 로그에 찍히지 않게 한다. */
	@Override
	public String toString() {
		return "SignUpInfo[***]";
	}
}
