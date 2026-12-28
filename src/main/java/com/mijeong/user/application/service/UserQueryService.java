package com.mijeong.user.application.service;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.user.application.usecase.UserQueryUseCase;
import com.mijeong.user.application.usecase.UserView;
import com.mijeong.user.domain.model.User;
import com.mijeong.user.domain.repository.UserRepository;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
class UserQueryService implements UserQueryUseCase {

	private final UserRepository userRepository;

	@Override
	@Transactional(readOnly = true)
	public UserView getMe(long userId) {
		// 세션은 남았는데 이용자가 없으면 로그인하지 않은 것과 같다
		return userRepository.findById(userId).map(UserQueryService::toView)
				.orElseThrow(() -> new BusinessException(ErrorCode.AUTH_REQUIRED));
	}

	@Override
	@Transactional(readOnly = true)
	public Map<Long, String> getNicknames(Collection<Long> userIds) {
		return userRepository.findAllByIds(userIds).stream().collect(Collectors.toMap(User::getId, User::getNickname));
	}

	static UserView toView(User user) {
		return new UserView(user.getId(), user.getEmail(), user.getNickname());
	}
}
