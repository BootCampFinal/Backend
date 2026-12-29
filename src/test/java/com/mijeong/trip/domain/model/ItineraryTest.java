package com.mijeong.trip.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.trip.domain.model.Itinerary.Change;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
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

	@Test
	void 보낸_칸만_고치고_순서는_그대로다() {
		long a = add(1, null);
		long b = add(1, null);

		edit(b, Optional.of("09:30"), Optional.of("일출 보기"));
		assertNotes(b, LocalTime.of(9, 30), "일출 보기");
		edit(b, null, Optional.of(" 해돋이\n"));
		assertNotes(b, LocalTime.of(9, 30), " 해돋이\n");
		edit(b, Optional.empty(), null);
		assertNotes(b, null, " 해돋이\n");
		edit(b, null, Optional.empty());
		assertNotes(b, null, null);

		assertDay(1, a, b);
	}

	@Test
	void 빈칸뿐인_메모는_없는_것이다() {
		long item = add(1, null);

		for (String blank : List.of("", " ", " \n\t ")) {
			edit(item, null, Optional.of("메모"));
			edit(item, null, Optional.of(blank));
			assertNotes(item, null, null);
		}
	}

	@Test
	void t41_메모는_500자까지고_이모지도_한_글자다() {
		long item = add(1, null);

		edit(item, null, Optional.of("😀".repeat(500)));
		assertInvalid(() -> edit(item, null, Optional.of("가".repeat(501))));

		assertNotes(item, null, "😀".repeat(500));
	}

	@Test
	void 시각은_00_00부터_23_59까지만_된다() {
		long item = add(1, null);

		for (String wrong : List.of("24:00", "9:30", "09:60", "09:30:00", "0930", "", " 09:30", "오전 9시")) {
			assertInvalid(() -> edit(item, Optional.of(wrong), null));
		}
		edit(item, Optional.of("00:00"), null);
		assertNotes(item, LocalTime.MIDNIGHT, null);
		edit(item, Optional.of("23:59"), null);
		assertNotes(item, LocalTime.of(23, 59), null);
	}

	@Test
	void 옮겨도_시각과_메모가_따라간다() {
		long a = add(1, null);
		long b = add(1, null);
		edit(b, Optional.of("09:30"), Optional.of("메모"));

		move(b, 2, null);
		move(a, 2, b);

		assertDay(2, a, b);
		assertNotes(b, LocalTime.of(9, 30), "메모");
	}

	@Test
	void 빼면_그날의_뒤_항목만_당겨지고_뺀_항목은_있던_자리를_기억한다() {
		long a = add(1, null);
		long b = add(1, null);
		long c = add(1, null);
		long other = add(2, null);

		Change change = itinerary().remove(b, NOW);

		assertThat(change.moved()).extracting(PlanItem::id).containsExactly(c);
		assertThat(change.item().dayNumber()).isEqualTo(1);
		assertThat(change.item().position()).isEqualTo(1);
		saved.removeIf(item -> item.id() == b);
		apply(change.moved());
		assertDay(1, a, c);
		assertDay(2, other);
	}

	@Test
	void 이_회의실에_없는_항목은_고치거나_뺄_수_없고_틀린_값을_먼저_알린다() {
		for (Runnable action : List.<Runnable>of(() -> itinerary().edit(999, null, null, NOW),
				() -> itinerary().remove(999, NOW))) {
			assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,
					e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND));
		}
		assertInvalid(() -> itinerary().edit(999, Optional.of("24:00"), null, NOW));
	}

	private void edit(long id, @Nullable Optional<String> startTime, @Nullable Optional<String> memo) {
		apply(List.of(itinerary().edit(id, startTime, memo, NOW)));
	}

	private void assertNotes(long id, @Nullable LocalTime startTime, @Nullable String memo) {
		PlanItem item = saved.stream().filter(each -> each.id() == id).findFirst().orElseThrow();
		assertThat(item.startTime()).isEqualTo(startTime);
		assertThat(item.memo()).isEqualTo(memo);
	}

	private long add(@Nullable Integer day, @Nullable Long before) {
		Change change = itinerary().add(31, day, before, 7, NOW);
		apply(change.moved());
		long id = nextId++;
		PlanItem item = change.item();
		saved.add(new PlanItem(id, item.roomId(), item.placeId(), item.dayNumber(), item.position(), item.startTime(),
				item.memo(), item.createdBy(), item.createdAt(), item.updatedAt()));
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
