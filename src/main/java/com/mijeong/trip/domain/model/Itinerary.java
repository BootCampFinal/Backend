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
import java.util.Set;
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

	/**
	 * 숨겼던 항목을 있던 날의 있던 순서에 다시 넣고, 날이나 순서를 바꿔 저장할 항목을 돌려준다. 그사이 여행 기간이 줄어 없어진
	 * 날의 항목은 날짜 미정 칸 끝에 붙인다.
	 *
	 * @param hidden 같은 삭제 기록으로 숨긴 항목. 일차와 그 안의 순서대로 있어야 한다
	 */
	public List<PlanItem> restore(List<PlanItem> hidden, Instant now) {
		return restore(hidden, Set.of(), now);
	}

	/**
	 * 함께 숨겼던 항목 가운데 일부만 되돌린다. 되돌리지 않는 후보지의 항목이 차지하던 자리는 당긴다.
	 *
	 * @param skippedPlaceIds 되돌리지 않는 후보지
	 */
	public List<PlanItem> restore(List<PlanItem> all, Set<Long> skippedPlaceIds, Instant now) {
		List<PlanItem> hidden = all.stream().filter(item -> !skippedPlaceIds.contains(item.placeId())).toList();
		List<PlanItem> changed = new ArrayList<>();
		hidden.stream().map(item -> isOutsideTrip(item) ? null : item.dayNumber()).distinct().forEach(day -> {
			List<PlanItem> arrived = new ArrayList<>(
					items.stream().filter(item -> Objects.equals(item.dayNumber(), day)).toList());
			// 있던 순서가 작은 것부터 넣어야 함께 지운 항목들이 제자리를 찾는다
			hidden.stream().filter(item -> !isOutsideTrip(item) && Objects.equals(item.dayNumber(), day))
					.forEach(item -> {
						long gaps = all.stream()
								.filter(each -> skippedPlaceIds.contains(each.placeId())
										&& Objects.equals(each.dayNumber(), item.dayNumber())
										&& each.position() < item.position())
								.count();
						arrived.add(Math.min(item.position() - (int) gaps, arrived.size()), item);
					});
			if (day == null) {
				hidden.stream().filter(this::isOutsideTrip).forEach(arrived::add);
			}
			renumber(arrived, day, now, changed);
		});
		return changed;
	}

	/**
	 * 숨긴 항목의 순서는 지운 때에 보이던 것을 기준으로 적혀 있다. 지운 순서와 다르게 되돌리면 그 기준이 달라지므로 다시 센다.
	 * 뒤에 지운 것을 거꾸로 끼워 넣어 이번 삭제 직전의 모습을 만든 뒤, 앞의 삭제부터 다시 빼며 번호를 읽는다.
	 *
	 * @param hidden 지금 되돌리는 삭제가 숨겼던 항목. 일차와 그 안의 순서대로
	 * @param skippedPlaceIds 되돌리지 않는 후보지
	 * @param later 그 뒤에 지워 아직 숨어 있는 항목. 삭제한 순서대로 묶고, 묶음 안은 순서대로
	 */
	public Repositioned reposition(List<PlanItem> hidden, Set<Long> skippedPlaceIds, List<List<PlanItem>> later,
			Instant now) {
		List<PlanItem> restored = new ArrayList<>();
		List<PlanItem> moved = new ArrayList<>();
		// 여행 기간 밖이 된 항목은 날짜 미정 칸 끝에 붙으므로 그대로 둔다
		hidden.stream().filter(this::isOutsideTrip).forEach(restored::add);
		hidden.stream().filter(item -> !isOutsideTrip(item)).map(PlanItem::dayNumber).distinct().forEach(day -> {
			List<PlanItem> line = new ArrayList<>(
					items.stream().filter(item -> Objects.equals(item.dayNumber(), day)).toList());
			List<List<PlanItem>> ofDay = later.stream()
					.map(group -> group.stream().filter(item -> Objects.equals(item.dayNumber(), day)).toList())
					.toList();
			for (int group = ofDay.size() - 1; group >= 0; group--) {
				insert(line, ofDay.get(group));
			}
			List<PlanItem> ofRestored = hidden.stream().filter(item -> Objects.equals(item.dayNumber(), day)).toList();
			insert(line, ofRestored);
			List<PlanItem> remaining = new ArrayList<>(line);
			ofDay.forEach(remaining::removeAll);
			ofRestored.forEach(item -> restored.add(item.placeAt(day, remaining.indexOf(item), now)));
			line.removeIf(item -> ofRestored.contains(item) && skippedPlaceIds.contains(item.placeId()));
			for (List<PlanItem> group : ofDay) {
				for (PlanItem item : group) {
					if (line.indexOf(item) != item.position()) {
						moved.add(item.placeAt(day, line.indexOf(item), now));
					}
				}
				line.removeAll(group);
			}
		});
		return new Repositioned(restored, moved);
	}

	private static void insert(List<PlanItem> line, List<PlanItem> group) {
		group.forEach(item -> line.add(Math.min(item.position(), line.size()), item));
	}

	private boolean isOutsideTrip(PlanItem item) {
		return item.dayNumber() != null && item.dayNumber() > tripDays;
	}

	/** 순서와 날짜를 바꾼다. 이 회의실에 없는 항목이면 NOT_FOUND를 던진다. */
	public Change move(long itemId, @Nullable Integer dayNumber, @Nullable Long beforeItemId, Instant now) {
		checkDay(dayNumber);
		PlanItem moving = item(itemId);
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
		PlanItem item = item(itemId);
		return item.withNotes(startTime == null ? item.startTime() : newStartTime,
				memo == null ? item.memo() : newMemo, now);
	}

	/** 항목을 빼고 그날의 남은 순서를 당긴다. 이 회의실에 없는 항목이면 NOT_FOUND를 던진다. */
	public Change remove(long itemId, Instant now) {
		PlanItem removed = item(itemId);
		List<PlanItem> changed = new ArrayList<>();
		renumber(itemsOf(removed.dayNumber(), removed), removed.dayNumber(), now, changed);
		return new Change(removed, changed);
	}

	/** 지우는 후보지들의 항목을 모두 빼고 남은 순서를 당긴다. 번호가 바뀐 항목을 돌려준다. */
	public List<PlanItem> removePlaces(Set<Long> placeIds, Instant now) {
		List<PlanItem> changed = new ArrayList<>();
		items.stream().filter(item -> placeIds.contains(item.placeId())).map(PlanItem::dayNumber).distinct()
				.forEach(day -> renumber(items.stream()
						.filter(item -> !placeIds.contains(item.placeId()) && Objects.equals(item.dayNumber(), day))
						.toList(), day, now, changed));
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

	/** 이 회의실의 항목. 없으면 NOT_FOUND를 던진다. */
	public PlanItem item(long itemId) {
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
	 * @param restored 되돌릴 항목. 순서를 지금 기준으로 다시 센 것
	 * @param moved 순서를 바꿔 적어야 하는, 아직 숨어 있는 항목
	 */
	public record Repositioned(List<PlanItem> restored, List<PlanItem> moved) {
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
