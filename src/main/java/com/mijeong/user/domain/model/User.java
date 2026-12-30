package com.mijeong.user.domain.model;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.FieldError;
import java.time.Instant;
import java.util.List;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

/** 이용자. 소셜 로그인만 쓰면 이메일과 비밀번호가 없을 수 있다. */
@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class User {

	/** 저장하기 전에는 없다. */
	private final @Nullable Long id;
	private final @Nullable String email;
	private final @Nullable String passwordHash;
	private final String nickname;
	private final Instant createdAt;

	public static User signUp(SignUpInfo info, String passwordHash, Instant now) {
		return new User(null, info.email(), passwordHash, info.nickname(), now);
	}

	/**
	 * 소셜 계정으로 처음 온 사람. 비밀번호가 없고, 이메일도 없을 수 있다.
	 *
	 * @param email 확인된 이메일만 받는다. 저장할 수 없는 길이면 없는 것으로 본다
	 * @param number 소셜 이름을 쓸 수 없을 때 임시 닉네임에 붙일 수
	 */
	public static User signUpWithSocial(@Nullable String email, @Nullable String name, int number, Instant now) {
		String stored = email == null || email.isBlank() || email.length() > 255 ? null
				: SignUpInfo.normalizeEmail(email);
		return new User(null, stored, null, Nickname.fromSocialName(name, number), now);
	}

	public User changeNickname(String newNickname) {
		String text = Nickname.normalize(newNickname);
		List<FieldError> errors = Nickname.findErrors(text);
		if (!errors.isEmpty()) {
			throw BusinessException.invalidInput(errors);
		}
		return new User(id, email, passwordHash, text, createdAt);
	}

	/** 저장된 값을 되살린다. */
	public static User restore(long id, @Nullable String email, @Nullable String passwordHash, String nickname,
			Instant createdAt) {
		return new User(id, email, passwordHash, nickname, createdAt);
	}
}
