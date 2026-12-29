package com.mijeong.trip.domain.model;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** 삭제 기록. 지운 것은 이 번호를 달고 숨는다. 저장하기 전에는 id가 없다. */
public record Deletion(@Nullable Long id, long roomId, long userId, DeletionTarget target, long targetId,
		Instant createdAt) {

	public static Deletion ofPlace(long roomId, long userId, long placeId, Instant now) {
		return new Deletion(null, roomId, userId, DeletionTarget.PLACE, placeId, now);
	}

	public static Deletion ofPlanItem(long roomId, long userId, long itemId, Instant now) {
		return new Deletion(null, roomId, userId, DeletionTarget.PLAN_ITEM, itemId, now);
	}

	public static Deletion ofFolder(long roomId, long userId, long folderId, Instant now) {
		return new Deletion(null, roomId, userId, DeletionTarget.FOLDER, folderId, now);
	}
}
