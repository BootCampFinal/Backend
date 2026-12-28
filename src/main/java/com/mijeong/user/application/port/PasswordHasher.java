package com.mijeong.user.application.port;

import org.jspecify.annotations.Nullable;

public interface PasswordHasher {

	String hash(String password);

	/** hash가 null이면(없는 이메일, 소셜 로그인만 쓰는 이용자) 같은 시간을 들인 뒤 false를 돌려준다. */
	boolean matches(String password, @Nullable String hash);
}
