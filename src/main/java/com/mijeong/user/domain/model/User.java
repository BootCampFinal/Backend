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
