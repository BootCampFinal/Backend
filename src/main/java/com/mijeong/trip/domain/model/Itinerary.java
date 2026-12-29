package com.mijeong.trip.domain.model;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.global.error.FieldError;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** 회의실의 일정 전체. 날마다, 그리고 날짜 미정 칸에서도 순서가 0부터 빈틈없이 이어지게 한다. */
public class Itinerary {

	private final long roomId;
	/** 시작일을 포함한 여행 일수. 날짜를 정하지 않았으면 0. */
	private final int tripDays;
	/** 같은 날의 항목은 순서대로 들어 있다. */
	private final List<PlanItem> items;

	/** @param items 같은 날의 항목은 순서대로 있어야 한다 */
	public Itinerary(long roomId, int tripDays, List<PlanItem> items) {
		this.roomId = roomId;
		this.tripDays = tripDays;
		this.items = List.copyOf(items);
	}

	/** 후보지를 담는다. 같은 날에 같은 후보지를 여러 번 담을 수 있다 (T-37). */
	public Change add(long placeId, @Nullable Integer dayNumber, @Nullable Long beforeItemId, long userId,
			Instant now) {
		checkDay(dayNumber);
		PlanItem added = new PlanItem(null, roomId, placeId, dayNumber, 0, null, null, userId, now, now);
		return arrange(added, dayNumber, beforeItemId, now);
	}

	/** 순서와 날짜를 바꾼다. 이 회의실에 없는 항목이면 NOT_FOUND를 던진다. */
	public Change move(long itemId, @Nullable Integer dayNumber, @Nullable Long beforeItemId, Instant now) {
		checkDay(dayNumber);
		PlanItem moving = find(itemId);
		if (Objects.equals(beforeItemId, moving.id()) && Objects.equals(dayNumber, moving.dayNumber())) {
			// 자기 자신 앞은 지금 자리다 (T-68)
			return new Change(moving, List.of());
		}
		return arrange(moving, dayNumber, beforeItemId, now);
	}

	/**
	 * 시작 시각과 메모를 고친다. 순서는 그대로다. 받은 것이 null이면 그 칸은 두고, 비어 있으면 비운다. 이 회의실에 없는
	 * 항목이면 NOT_FOUND를 던진다.
	 */
	public PlanItem edit(long itemId, @Nullable Optional<String> startTime, @Nullable Optional<String> memo,
			Instant now) {
		// 틀린 값(400)을 없는 항목(404)보다 먼저 알린다 (08의 확인 순서)
		LocalTime newStartTime = startTime == null ? null : startTime.map(PlanItem::parseStartTime).orElse(null);
		String newMemo = memo == null ? null : memo.map(PlanItem::checkMemo).orElse(null);
		PlanItem item = find(itemId);
		return item.withNotes(startTime == null ? item.startTime() : newStartTime,
				memo == null ? item.memo() : newMemo, now);
	}

	/** 항목을 빼고 그날의 남은 순서를 당긴다. 이 회의실에 없는 항목이면 NOT_FOUND를 던진다. */
	public Change remove(long itemId, Instant now) {
		PlanItem removed = find(itemId);
		List<PlanItem> changed = new ArrayList<>();
		renumber(itemsOf(removed.dayNumber(), removed), removed.dayNumber(), now, changed);
		return new Change(removed, changed);
	}

	/** 지우는 후보지의 항목을 모두 빼고 남은 순서를 당긴다. 번호가 바뀐 항목을 돌려준다. */
	public List<PlanItem> removePlace(long placeId, Instant now) {
		List<PlanItem> changed = new ArrayList<>();
		items.stream().filter(item -> item.placeId() == placeId).map(PlanItem::dayNumber).distinct()
				.forEach(day -> renumber(items.stream()
						.filter(item -> item.placeId() != placeId && Objects.equals(item.dayNumber(), day)).toList(),
						day, now, changed));
		return changed;
	}

	/**
	 * 여행 기간 밖이 된 날의 항목을 일차와 순서대로 날짜 미정 칸 끝에 붙인다 (T-14, T-58). 기간이 없으면(0일) 모든 날이
	 * 밖이다.
	 */
	public Shortened shorten(Instant now) {
		List<PlanItem> undated = itemsOf(null, null);
		// 정렬은 같은 날 안의 순서를 그대로 둔다
		List<PlanItem> outside = items.stream()
				.filter(item -> item.dayNumber() != null && item.dayNumber() > tripDays)
				.sorted(Comparator.comparing(PlanItem::dayNumber))
				.toList();
		undated.addAll(outside);
		List<PlanItem> changed = new ArrayList<>();
		renumber(undated, null, now, changed);
		return new Shortened(outside.size(), changed);
	}

	private PlanItem find(long itemId) {
		return items.stream().filter(item -> item.id() == itemId).findFirst()
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}

	/** 앞에 놓을 항목이 그날에 없으면 맨 끝에 놓는다 (T-39, T-67). */
	private Change arrange(PlanItem target, @Nullable Integer dayNumber, @Nullable Long beforeItemId, Instant now) {
		List<PlanItem> arrived = itemsOf(dayNumber, target);
		int index = 0;
		while (index < arrived.size() && !arrived.get(index).id().equals(beforeItemId)) {
			index++;
		}
		arrived.add(index, target);

		List<PlanItem> changed = new ArrayList<>();
		if (target.id() != null && !Objects.equals(dayNumber, target.dayNumber())) {
			renumber(itemsOf(target.dayNumber(), target), target.dayNumber(), now, changed);
		}
		renumber(arrived, dayNumber, now, changed);
		// 새 항목은 번호가 없으므로 따로 돌려준다
		changed.removeIf(item -> item.id() == null);
		return new Change(target.placeAt(dayNumber, index, now), changed);
	}

	private List<PlanItem> itemsOf(@Nullable Integer dayNumber, @Nullable PlanItem except) {
		return new ArrayList<>(items.stream()
				.filter(item -> item != except && Objects.equals(item.dayNumber(), dayNumber)).toList());
	}

	private static void renumber(List<PlanItem> day, @Nullable Integer dayNumber, Instant now, List<PlanItem> changed) {
		for (int position = 0; position < day.size(); position++) {
			PlanItem item = day.get(position);
			if (item.position() != position || !Objects.equals(item.dayNumber(), dayNumber)) {
				changed.add(item.placeAt(dayNumber, position, now));
			}
		}
	}

	private void checkDay(@Nullable Integer dayNumber) {
		if (dayNumber != null && (dayNumber < 1 || dayNumber > tripDays)) {
			throw BusinessException.invalidInput(List.of(new FieldError("dayNumber", "여행 기간 안의 날을 골라 주세요.")));
		}
	}

	/**
	 * @param item 담거나 옮기거나 뺀 항목
	 * @param moved 날이나 순서가 바뀐, 이미 저장된 항목
	 */
	public record Change(PlanItem item, List<PlanItem> moved) {
	}

	/**
	 * @param movedOutCount 날짜 미정 칸으로 옮긴 항목 수
	 * @param moved 날이나 순서가 바뀐 항목
	 */
	public record Shortened(int movedOutCount, List<PlanItem> moved) {
	}
}
