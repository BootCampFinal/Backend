package com.mijeong.user.application.service;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.user.application.command.LoginCommand;
import com.mijeong.user.application.command.SignUpCommand;
import com.mijeong.user.application.port.PasswordHasher;
import com.mijeong.user.application.usecase.UserCommandUseCase;
import com.mijeong.user.application.usecase.UserView;
import com.mijeong.user.domain.event.NicknameChangedEvent;
import com.mijeong.user.domain.model.DuplicateEmailException;
import com.mijeong.user.domain.model.SignUpInfo;
import com.mijeong.user.domain.model.User;
import com.mijeong.user.domain.repository.UserRepository;
import java.time.Clock;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
class UserCommandService implements UserCommandUseCase {

	private final UserRepository userRepository;
	private final PasswordHasher passwordHasher;
	private final ApplicationEventPublisher events;
	private final Clock clock;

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
