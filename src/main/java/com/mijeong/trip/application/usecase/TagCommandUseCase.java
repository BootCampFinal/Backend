package com.mijeong.trip.application.usecase;

import org.jspecify.annotations.Nullable;

public interface TagCommandUseCase {

	/** 태그를 만든다 (API-26). 같은 이름이 있으면 CONFLICT를 던진다. */
	AddedView createTag(long roomId, long userId, @Nullable String name);

	/** 직접 만든 태그를 지우고 달려 있던 후보지는 기타로 바꾼다 (API-27). 처음부터 있는 태그면 CONFLICT를 던진다. */
	TagRemovedView deleteTag(long roomId, long userId, long tagId);
}
