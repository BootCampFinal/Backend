package com.mijeong.user.domain.repository;

import com.mijeong.user.domain.model.SocialAccount;
import com.mijeong.user.domain.model.User;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository {

	Optional<User> findById(long id);

	List<User> findAllByIds(Collection<Long> ids);

	Optional<User> findByEmail(String email);

	/**
	 * 새 이용자를 저장하고 번호가 붙은 이용자를 돌려준다.
	 *
	 * @throws com.mijeong.user.domain.model.DuplicateEmailException 그사이 같은 이메일이 먼저 저장됐을 때
	 */
	User add(User user);

	Optional<User> findBySocialAccount(SocialAccount account);

	/** 소셜 계정을 이용자에 연결한다. 이미 연결된 계정이면 DataIntegrityViolationException이 난다. */
	void link(long userId, SocialAccount account);

	/** 닉네임만 저장한다. */
	void updateNickname(User user);
}
