package com.mijeong.user.application.usecase;

public interface UserQueryUseCase {

	/** 내 정보 (API-05). */
	UserView getMe(long userId);
}
