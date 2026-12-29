package com.mijeong.history.infrastructure.adapter;

import com.mijeong.history.application.port.UserPort;
import com.mijeong.user.application.usecase.UserQueryUseCase;
import java.util.Collection;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component("historyUserAdapter")
@RequiredArgsConstructor
class UserAdapter implements UserPort {

	private final UserQueryUseCase userQueryUseCase;

	@Override
	public Map<Long, String> getNicknames(Collection<Long> userIds) {
		return userQueryUseCase.getNicknames(userIds);
	}
}
