package com.mijeong.trip.domain.model;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * 날짜에 담은 후보지. 저장하기 전에는 id가 없다.
 *
 * @param dayNumber 몇 일차인지. 없으면 날짜 미정 칸
 * @param position 그날 안의 순서. 0부터
 */
public record PlanItem(@Nullable Long id, long roomId, long placeId, @Nullable Integer dayNumber, int position,
		long createdBy, Instant createdAt, Instant updatedAt) {

	PlanItem placeAt(@Nullable Integer newDay, int newPosition, Instant now) {
		return new PlanItem(id, roomId, placeId, newDay, newPosition, createdBy, createdAt, now);
	}
}
