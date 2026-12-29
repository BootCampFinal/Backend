package com.mijeong.history.application.usecase;

import org.jspecify.annotations.Nullable;

public interface ChangeQueryUseCase {

	/** 변경 기록 (API-42). 일행이 아니면 NOT_FOUND를 던진다. */
	ChangePageView getChanges(long roomId, long userId, @Nullable Long before);
}
