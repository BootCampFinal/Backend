package com.mijeong.history.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class ChangeLogTest {

	private static final Instant NOW = Instant.parse("2026-12-24T06:00:00Z");

	private final ChangeLog first = update(1, "a", "b", NOW);

	@Test
	void 같은_사람이_1분_안에_고치면_합치고_1분이_지나면_합치지_않는다() {
		assertThat(first.canMerge(update(1, "b", "c", NOW.plusSeconds(60)))).isTrue();
		assertThat(first.canMerge(update(1, "b", "c", NOW.plusMillis(60_001)))).isFalse();
		assertThat(first.canMerge(update(2, "b", "c", NOW.plusSeconds(1)))).isFalse();
	}

	@Test
	void 합치면_처음_전_값과_마지막_새_값이_남는다() {
		ChangeLog merged = first.merge(update(1, "b", "c", NOW.plusSeconds(30)));

		assertThat(merged.oldValue()).isEqualTo("a");
		assertThat(merged.newValue()).isEqualTo("c");
		assertThat(merged.changedAt()).isEqualTo(NOW.plusSeconds(30));
		assertThat(merged.isUnchanged()).isFalse();
		assertThat(first.merge(update(1, "b", "a", NOW)).isUnchanged()).isTrue();
	}

	@Test
	void 고친_것이_아니면_값이_같아도_적고_합치지_않는다() {
		ChangeLog moved = new ChangeLog(1L, 1, 1, "MOVE", "PLAN_ITEM", 1, "곳", "dayNumber", "1", "1", NOW);

		assertThat(moved.isUnchanged()).isFalse();
		assertThat(moved.isMergeable()).isFalse();
	}

	private static ChangeLog update(long userId, String oldValue, String newValue, Instant at) {
		return new ChangeLog(1L, 1, userId, "UPDATE", "PLAN_ITEM", 1, "곳", "memo", oldValue, newValue, at);
	}
}
