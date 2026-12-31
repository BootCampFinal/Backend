package com.mijeong.history.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * 누가 무엇을 바꿨는지 한 줄. 저장하기 전에는 id가 없다.
 *
 * @param targetName 바꾼 때의 이름
 * @param changedAt 바꾼 때. 합친 줄은 마지막에 바꾼 때
 */
public record ChangeLog(@Nullable Long id, long roomId, long userId, String action, String targetType, long targetId,
		String targetName, @Nullable String field, @Nullable String oldValue, @Nullable String newValue,
		Instant changedAt) {

	private static final String UPDATE = "UPDATE";
	private static final Duration MERGE_WITHIN = Duration.ofMinutes(1);

	/** 고쳤는데 값이 그대로다. 적지 않는다 (T-74). */
	public boolean isUnchanged() {
		return action.equals(UPDATE) && Objects.equals(oldValue, newValue);
	}

	/**
	 * 이 줄의 칸을 함께 바꿀 수 있는 것의 종류. 이 종류를 지우거나 되돌린 뒤에는 그 전의 줄에 합치지 않는다. 기록에는 일정 항목의
	 * 후보지나 후보지의 폴더가 없으므로 어느 것을 지웠는지는 가리지 않는다.
	 */
	public Set<String> typesThatBlockMerge() {
		if (targetType.equals("PLAN_ITEM")) {
			return Set.of("PLACE", "FOLDER");
		}
		if (targetType.equals("PLACE")) {
			// 태그를 지우면 그 태그의 후보지는 「기타」가 된다
			return "tagId".equals(field) ? Set.of("FOLDER", "TAG") : Set.of("FOLDER");
		}
		// 같은 것을 지운 것은 따로 확인한다
		return Set.of();
	}

	/** 고친 것만 합친다. */
	public boolean isMergeable() {
		return action.equals(UPDATE);
	}

	/**
	 * 같은 칸의 마지막 기록인 이 줄에 다음 것을 합칠 수 있는가. 같은 사람이 1분 안에 이어 고친 것이어야 한다 (T-73).
	 */
	public boolean canMerge(ChangeLog next) {
		return isMergeable() && next.isMergeable() && userId == next.userId
				&& !next.changedAt.isAfter(changedAt.plus(MERGE_WITHIN));
	}

	/** 전 값은 처음 것을 두고 새 값, 이름, 때를 뒤의 것으로 바꾼다. */
	public ChangeLog merge(ChangeLog next) {
		return new ChangeLog(id, roomId, userId, action, targetType, targetId, next.targetName, field, oldValue,
				next.newValue, next.changedAt);
	}
}
