package com.mijeong.room.domain.model;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.global.error.FieldError;
import java.time.Instant;
import java.util.List;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Room {

	private static final String KOREA = "KR";
	private static final long FIRST_VERSION = 1;
	/** 방장을 포함한 인원. */
	private static final int MEMBERS_MAX = 8;

	/** 저장하기 전에는 없다. */
	private final @Nullable Long id;
	private final RoomInfo info;
	private final Journey journey;
	private final String country;
	/** 초대 링크로 들어온 사람이 받는 권한. */
	private final RoomRole linkRole;
	private final long version;
	private final Instant createdAt;
	private final Instant updatedAt;

	public static Room create(RoomInfo info, Journey journey, Instant now) {
		return new Room(null, info, journey, KOREA, RoomRole.VIEWER, FIRST_VERSION, now, now);
	}

	/** 저장된 값을 되살린다. */
	public static Room restore(long id, RoomInfo info, Journey journey, String country, RoomRole linkRole,
			long version, Instant createdAt, Instant updatedAt) {
		return new Room(id, info, journey, country, linkRole, version, createdAt, updatedAt);
	}

	/** 버전과 바뀐 때는 저장한 뒤에 버전을 올릴 때 함께 바뀐다. */
	public Room changeInfo(RoomInfo info, Journey journey) {
		return new Room(id, info, journey, country, linkRole, version, createdAt, updatedAt);
	}

	/** 이미 들어온 사람의 권한은 바뀌지 않는다. */
	public Room changeLinkRole(RoomRole linkRole) {
		return new Room(id, info, journey, country, linkRole, version, createdAt, updatedAt);
	}

	/** 지우기 전에 적은 이름은 글자까지 같아야 한다 (T-16). 실수로 지우는 것을 막는다. */
	public void requireSameName(@Nullable String typed) {
		if (!info.name().equals(typed)) {
			throw BusinessException.invalidInput(List.of(new FieldError("name", "회의실 이름을 똑같이 적어 주세요.")));
		}
	}

	/** 초대 링크로 새 일행을 받는다. memberCount는 회의실 줄을 잠근 뒤에 센 지금의 인원이다. */
	public RoomMember admit(long userId, int memberCount, Instant now) {
		if (memberCount >= MEMBERS_MAX) {
			throw new BusinessException(ErrorCode.ROOM_FULL);
		}
		return new RoomMember(null, id, userId, linkRole, now);
	}
}
