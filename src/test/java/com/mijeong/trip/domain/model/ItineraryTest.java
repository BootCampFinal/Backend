package com.mijeong.trip.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.trip.domain.model.Itinerary.Change;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** DB 없이 일차와 순서 규칙을 본다. 바뀐 것을 저장하는 것처럼 목록에 반영하며 확인한다. */
class ItineraryTest {

	private static final Instant NOW = Instant.parse("2026-12-29T00:00:00Z");

	private final List<PlanItem> saved = new ArrayList<>();
	private int tripDays = 3;
	private long nextId = 1;

	@Test
	void t37_같은_후보지를_같은_날에_두_번_담을_수_있다() {
		long first = add(1, null);
		long second = add(1, null);

		assertDay(1, first, second);
	}

	@Test
	void t38_여행_일수_안의_날만_담고_옮길_수_있다() {
		long item = add(3, null);

		for (int day : new int[] { 0, 4, -1 }) {
			assertInvalid(() -> add(day, null));
			assertInvalid(() -> move(item, day, null));
		}
		assertDay(3, item);
	}

	@Test
	void 날짜가_없는_회의실은_날짜_미정_칸에만_담는다() {
		tripDays = 0;

		assertInvalid(() -> add(1, null));
		assertDay(null, add(null, null));
	}

	@Test
	void 앞에_놓을_항목을_주면_그_앞에_담는다() {
		long a = add(1, null);
		long b = add(1, null);
		long c = add(1, b);

		assertDay(1, a, c, b);
	}

	@Test
	void t39_t67_앞에_놓을_항목이_그날에_없으면_맨_끝에_놓는다() {
		long a = add(2, null);
		long other = add(3, null);
		long moving = add(1, null);

		move(moving, 2, other);
		assertDay(2, a, moving);

		move(a, 2, 999L);
		assertDay(2, moving, a);
		assertDay(1);
		assertDay(3, other);
	}

	@Test
	void t68_자기_자신_앞에_놓으면_순서_그대로다() {
		long a = add(1, null);
		long b = add(1, null);
		long c = add(1, null);

		assertThat(move(b, 1, b).moved()).isEmpty();
		assertDay(1, a, b, c);
	}

	@Test
	void 다른_날과_날짜_미정_칸으로_옮기면_두_칸의_순서를_다시_매긴다() {
		long a = add(1, null);
		long b = add(1, null);
		long c = add(1, null);
		long d = add(null, null);

		move(a, null, d);
		assertDay(1, b, c);
		assertDay(null, a, d);

		// 자기 자신 앞이라도 다른 날이면 그날의 맨 끝이다
		move(a, 2, a);
		assertDay(2, a);
		assertDay(null, d);
	}

	@Test
	void 순서가_바뀐_항목만_저장_대상이다() {
		long a = add(1, null);
		long b = add(1, null);
		long c = add(1, null);

		assertThat(move(c, 1, b).moved()).extracting(PlanItem::id).containsExactlyInAnyOrder(b, c);
		assertDay(1, a, c, b);
	}

	@Test
	void 한_날에_10곳_넘게_담고_옮길_수_있다() {
		List<Long> ids = new ArrayList<>();
		for (int i = 0; i < 12; i++) {
			ids.add(add(1, null));
		}
		move(ids.get(11), 1, ids.get(0));

		ids.add(0, ids.remove(11));
		assertDay(1, ids.toArray(Long[]::new));
	}

	@Test
	void 이_회의실에_없는_항목은_옮길_수_없다() {
		assertThatThrownBy(() -> move(999, 1, null)).isInstanceOfSatisfying(BusinessException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND));
	}

	private long add(@Nullable Integer day, @Nullable Long before) {
		Change change = itinerary().add(31, day, before, 7, NOW);
		apply(change.moved());
		long id = nextId++;
		PlanItem item = change.item();
		saved.add(new PlanItem(id, item.roomId(), item.placeId(), item.dayNumber(), item.position(), item.createdBy(),
				item.createdAt(), item.updatedAt()));
		return id;
	}

	private Change move(long id, @Nullable Integer day, @Nullable Long before) {
		Change change = itinerary().move(id, day, before, NOW);
		apply(change.moved());
		return change;
	}

	private Itinerary itinerary() {
		return new Itinerary(5, tripDays,
				saved.stream().sorted(Comparator.comparingInt(PlanItem::position)).toList());
	}

	private void apply(List<PlanItem> moved) {
		moved.forEach(item -> saved.replaceAll(old -> old.id().equals(item.id()) ? item : old));
	}

	/** 그날의 항목이 이 순서이고 번호가 0부터 빈틈없이 이어지는지 본다. */
	private void assertDay(@Nullable Integer day, Long... ids) {
		List<PlanItem> items = saved.stream()
				.filter(item -> java.util.Objects.equals(item.dayNumber(), day))
				.sorted(Comparator.comparingInt(PlanItem::position)).toList();
		assertThat(items).extracting(PlanItem::id).containsExactly(ids);
		for (int i = 0; i < items.size(); i++) {
			assertThat(items.get(i).position()).isEqualTo(i);
		}
	}

	private static void assertInvalid(Runnable action) {
		assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT));
	}
}
