package com.mijeong.user.application.usecase;

import java.util.Collection;
import java.util.Map;

public interface UserQueryUseCase {

	/** 내 정보 (API-05). */
	UserView getMe(long userId);

	/** 이용자 번호로 닉네임을 찾는다. 없는 번호는 결과에도 없다. */
	Map<Long, String> getNicknames(Collection<Long> userIds);
}
