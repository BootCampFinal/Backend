package com.mijeong.room.application.usecase;

import org.jspecify.annotations.Nullable;

public interface InviteQueryUseCase {

	/** 초대 링크 보기 (API-12). 일행이 아니면 NOT_FOUND를 던진다. */
	InviteView getInvite(long roomId, long userId);

	/** 입장 전 확인 (API-15). 로그인하지 않았으면 userId가 없다. */
	InvitePreviewView preview(String code, @Nullable Long userId);
}
