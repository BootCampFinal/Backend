package com.mijeong.room.domain.model;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** 참여 중인 일행. 저장하기 전에는 id가 없다. */
public record RoomMember(@Nullable Long id, long roomId, long userId, RoomRole role, Instant joinedAt) {

	public static RoomMember owner(long roomId, long userId, Instant now) {
		return new RoomMember(null, roomId, userId, RoomRole.OWNER, now);
	}

	/** 방장의 권한은 바꿀 수 없다. */
	public RoomMember changeRole(RoomRole newRole) {
		if (role == RoomRole.OWNER) {
			throw new BusinessException(ErrorCode.CONFLICT, "방장의 권한은 바꿀 수 없습니다.");
		}
		return new RoomMember(id, roomId, userId, newRole, joinedAt);
	}

	public void requireRemovable() {
		if (role == RoomRole.OWNER) {
			throw new BusinessException(ErrorCode.CONFLICT, "방장은 내보낼 수 없습니다.");
		}
	}

	public void requireLeavable() {
		if (role == RoomRole.OWNER) {
			throw new BusinessException(ErrorCode.CONFLICT, "방장은 나갈 수 없습니다. 회의실 삭제만 할 수 있습니다.");
		}
	}
}
