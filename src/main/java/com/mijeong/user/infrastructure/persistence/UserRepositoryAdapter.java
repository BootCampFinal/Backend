package com.mijeong.user.infrastructure.persistence;

import com.mijeong.user.domain.model.DuplicateEmailException;
import com.mijeong.user.domain.model.SocialAccount;
import com.mijeong.user.domain.model.User;
import com.mijeong.user.domain.repository.UserRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class UserRepositoryAdapter implements UserRepository {

	private final SpringDataUserRepository users;
	private final SpringDataSocialAccountRepository socialAccounts;

	@Override
	public Optional<User> findById(long id) {
		return users.findById(id).map(UserJpaEntity::toDomain);
	}

	@Override
	public List<User> findAllByIds(Collection<Long> ids) {
		return users.findAllById(ids).stream().map(UserJpaEntity::toDomain).toList();
	}

	@Override
	public Optional<User> findByEmail(String email) {
		return users.findByEmail(email).map(UserJpaEntity::toDomain);
	}

	@Override
	public User add(User user) {
		try {
			return users.saveAndFlush(UserJpaEntity.from(user)).toDomain();
		} catch (DataIntegrityViolationException e) {
			// 두 사람이 같은 이메일로 동시에 가입하면 나중 것이 여기서 막힌다
			if (String.valueOf(e.getMostSpecificCause().getMessage()).contains("uk_users_email")) {
				throw new DuplicateEmailException();
			}
			throw e;
		}
	}

	@Override
	public Optional<User> findBySocialAccount(SocialAccount account) {
		return socialAccounts.findByProviderAndProviderUserId(account.provider().name(), account.providerUserId())
				.flatMap(linked -> findById(linked.getUserId()));
	}

	@Override
	public void link(long userId, SocialAccount account) {
		socialAccounts.saveAndFlush(SocialAccountJpaEntity.of(userId, account));
	}

	@Override
	public void updateNickname(User user) {
		users.updateNickname(user.getId(), user.getNickname());
	}
}
