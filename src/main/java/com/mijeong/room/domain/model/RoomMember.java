package com.mijeong.room.domain.model;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** 참여 중인 일행. 저장하기 전에는 id가 없다. */
public record RoomMember(@Nullable Long id, long roomId, long userId, RoomRole role, Instant joinedAt) {

	public static RoomMember owner(long roomId, long userId, Instant now) {
		return new RoomMember(null, roomId, userId, RoomRole.OWNER, now);
	}
}
