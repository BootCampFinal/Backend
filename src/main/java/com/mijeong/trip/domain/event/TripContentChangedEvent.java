package com.mijeong.trip.domain.event;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * 여행 계획의 내용이 바뀌었다 (E-20~E-32, E-34). 받는 쪽은 같은 트랜잭션에서 처리한다 (결정 0003). 받는 쪽이
 * 여행 계획의 테이블을 읽지 않도록 바꾼 때의 이름과 값을 담는다.
 *
 * @param field 고치거나 옮긴 칸. 만들고 지울 때는 없다
 * @param oldValue 전 값. 비어 있었으면 없다
 * @param newValue 새 값. 비웠으면 없다
 */
public record TripContentChangedEvent(long roomId, long userId, Action action, TargetType targetType, long targetId,
		String targetName, @Nullable String field, @Nullable String oldValue, @Nullable String newValue,
		Instant changedAt) {

	public enum Action {
		CREATE, UPDATE, MOVE, DELETE, UNDO
	}

	public enum TargetType {
		FOLDER, TAG, PLACE, PLAN_ITEM
	}

	public static TripContentChangedEvent created(long roomId, long userId, TargetType type, long targetId, String name,
			Instant now) {
		return new TripContentChangedEvent(roomId, userId, Action.CREATE, type, targetId, name, null, null, null, now);
	}

	/** 값이 그대로여도 낸다. 적지 않는 것은 받는 쪽이 정한다. */
	public static TripContentChangedEvent updated(long roomId, long userId, TargetType type, long targetId, String name,
			String field, @Nullable Object oldValue, @Nullable Object newValue, Instant now) {
		return new TripContentChangedEvent(roomId, userId, Action.UPDATE, type, targetId, name, field, text(oldValue),
				text(newValue), now);
	}

	/** 일정 항목의 날짜나 순서를 바꿨다. 같은 날에서 순서만 바꾸면 두 값이 같다. */
	public static TripContentChangedEvent moved(long roomId, long userId, long itemId, String name,
			@Nullable Integer oldDay, @Nullable Integer newDay, Instant now) {
		return new TripContentChangedEvent(roomId, userId, Action.MOVE, TargetType.PLAN_ITEM, itemId, name, "dayNumber",
				text(oldDay), text(newDay), now);
	}

	public static TripContentChangedEvent deleted(long roomId, long userId, TargetType type, long targetId, String name,
			Instant now) {
		return new TripContentChangedEvent(roomId, userId, Action.DELETE, type, targetId, name, null, null, null, now);
	}

	public static TripContentChangedEvent undone(long roomId, long userId, TargetType type, long targetId, String name,
			Instant now) {
		return new TripContentChangedEvent(roomId, userId, Action.UNDO, type, targetId, name, null, null, null, now);
	}

	private static @Nullable String text(@Nullable Object value) {
		return value == null ? null : value.toString();
	}
}
