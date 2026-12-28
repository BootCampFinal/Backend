package com.mijeong.user.domain.repository;

import com.mijeong.user.domain.model.User;
import java.util.Optional;

public interface UserRepository {

	Optional<User> findById(long id);

	Optional<User> findByEmail(String email);

	/**
	 * 새 이용자를 저장하고 번호가 붙은 이용자를 돌려준다.
	 *
	 * @throws com.mijeong.user.domain.model.DuplicateEmailException 그사이 같은 이메일이 먼저 저장됐을 때
	 */
	User add(User user);
}
