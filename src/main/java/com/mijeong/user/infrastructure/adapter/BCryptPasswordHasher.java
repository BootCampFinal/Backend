package com.mijeong.user.infrastructure.adapter;

import com.mijeong.user.application.port.PasswordHasher;
import java.nio.charset.StandardCharsets;
import org.jspecify.annotations.Nullable;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
class BCryptPasswordHasher implements PasswordHasher {

	private static final int MAX_BYTES = 72;

	private final PasswordEncoder encoder = new BCryptPasswordEncoder();
	/** 없는 이메일도 비교를 한 번 해서, 걸린 시간으로 가입 여부를 알 수 없게 한다. */
	private final String dummyHash = encoder.encode("dummy");

	@Override
	public String hash(String password) {
		return encoder.encode(password);
	}

	@Override
	public boolean matches(String password, @Nullable String hash) {
		boolean matched = encoder.matches(password, hash == null ? dummyHash : hash);
		// BCrypt는 72바이트 뒤를 잘라 내고 비교하므로, 뒤에 글자를 덧붙인 비밀번호를 여기서 막는다
		return matched && hash != null && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
	}
}
