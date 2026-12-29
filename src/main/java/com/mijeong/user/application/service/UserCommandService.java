package com.mijeong.user.application.service;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.user.application.command.LoginCommand;
import com.mijeong.user.application.command.SignUpCommand;
import com.mijeong.user.application.command.SocialLoginCommand;
import com.mijeong.user.application.port.PasswordHasher;
import com.mijeong.user.application.usecase.UserCommandUseCase;
import com.mijeong.user.application.usecase.UserView;
import com.mijeong.user.domain.event.NicknameChangedEvent;
import com.mijeong.user.domain.model.DuplicateEmailException;
import com.mijeong.user.domain.model.SignUpInfo;
import com.mijeong.user.domain.model.SocialAccount;
import com.mijeong.user.domain.model.SocialProvider;
import com.mijeong.user.domain.model.User;
import com.mijeong.user.domain.repository.UserRepository;
import java.time.Clock;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

@Service
@RequiredArgsConstructor
class UserCommandService implements UserCommandUseCase {

	private final UserRepository userRepository;
	private final PasswordHasher passwordHasher;
	private final ApplicationEventPublisher events;
	private final Clock clock;
	private final TransactionOperations transaction;

	/** 한계: 비밀번호를 암호화하는 동안 DB 연결을 잡고 있다. 가입이 한꺼번에 몰리면 트랜잭션 밖으로 옮긴다. */
	@Override
	@Transactional
	public UserView signUp(SignUpCommand command) {
		SignUpInfo info = SignUpInfo.of(command.email(), command.password(), command.nickname());
		if (userRepository.findByEmail(info.email()).isPresent()) {
			throw new DuplicateEmailException();
		}
		User user = User.signUp(info, passwordHasher.hash(info.password()), clock.instant());
		return UserQueryService.toView(userRepository.add(user));
	}

	/** 비밀번호 확인이 오래 걸리므로 그동안 DB 연결을 잡아 두지 않게 트랜잭션을 열지 않는다. */
	@Override
	public UserView login(LoginCommand command) {
		Optional<User> user = userRepository.findByEmail(SignUpInfo.normalizeEmail(command.email()));
		String hash = user.map(User::getPasswordHash).orElse(null);
		if (!passwordHasher.matches(command.password(), hash)) {
			throw new BusinessException(ErrorCode.LOGIN_FAILED);
		}
		return UserQueryService.toView(user.orElseThrow());
	}

	/**
	 * 같은 계정의 첫 로그인이 동시에 두 번 오면 나중 것은 저장이 막힌다. 그때는 먼저 만든 이용자로 로그인한다. 막힌 뒤에
	 * 다시 읽어야 하므로 가입하는 부분만 트랜잭션으로 묶는다.
	 */
	@Override
	public UserView loginWithSocial(SocialLoginCommand command) {
		SocialAccount account = new SocialAccount(
				SocialProvider.valueOf(command.provider().toUpperCase(Locale.ROOT)), command.providerUserId());
		Optional<User> linked = userRepository.findBySocialAccount(account);
		if (linked.isPresent()) {
			return UserQueryService.toView(linked.get());
		}
		try {
			return UserQueryService.toView(transaction.execute(status -> signUp(account, command)));
		} catch (DuplicateEmailException | DataIntegrityViolationException e) {
			User first = userRepository.findBySocialAccount(account).orElseThrow(() -> e instanceof DuplicateEmailException
					// 같은 이메일의 계정과는 합치지 않는다
					? new BusinessException(ErrorCode.CONFLICT, "이미 가입한 이메일입니다. 처음 가입한 방법으로 로그인해 주세요.")
					: e);
			return UserQueryService.toView(first);
		}
	}

	private User signUp(SocialAccount account, SocialLoginCommand command) {
		User user = User.signUpWithSocial(command.verifiedEmail(), command.name(),
				ThreadLocalRandom.current().nextInt(10_000), clock.instant());
		if (user.getEmail() != null && userRepository.findByEmail(user.getEmail()).isPresent()) {
			throw new DuplicateEmailException();
		}
		User saved = userRepository.add(user);
		userRepository.link(saved.getId(), account);
		return saved;
	}

	@Override
	@Transactional
	public UserView changeNickname(long userId, String nickname) {
		// 세션은 남았는데 이용자가 없으면 로그인하지 않은 것과 같다
		User user = userRepository.findById(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.AUTH_REQUIRED)).changeNickname(nickname);
		userRepository.updateNickname(user);
		events.publishEvent(new NicknameChangedEvent(userId));
		return UserQueryService.toView(user);
	}
}
