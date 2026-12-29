package com.mijeong.history.application.usecase;

import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** @param hasNext 더 오래된 기록이 있는가 */
public record ChangePageView(List<ChangeView> items, boolean hasNext) {

	/**
	 * @param memberId 일행 번호. 닉네임이 겹쳐도 구분한다
	 * @param nickname 지금 닉네임
	 */
	public record ChangeView(long id, long memberId, String nickname, String action, String targetType, long targetId,
			String targetName, @Nullable String field, @Nullable String oldValue, @Nullable String newValue,
			Instant changedAt) {
	}
}
