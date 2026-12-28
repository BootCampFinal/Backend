package com.mijeong.room.domain.model;

import java.time.Instant;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Room {

	private static final String KOREA = "KR";
	private static final long FIRST_VERSION = 1;

	/** 저장하기 전에는 없다. */
	private final @Nullable Long id;
	private final RoomInfo info;
	private final String country;
	/** 초대 링크로 들어온 사람이 받는 권한. */
	private final RoomRole linkRole;
	private final long version;
	private final Instant createdAt;
	private final Instant updatedAt;

	public static Room create(RoomInfo info, Instant now) {
		return new Room(null, info, KOREA, RoomRole.VIEWER, FIRST_VERSION, now, now);
	}

	/** 저장된 값을 되살린다. */
	public static Room restore(long id, RoomInfo info, String country, RoomRole linkRole, long version,
			Instant createdAt, Instant updatedAt) {
		return new Room(id, info, country, linkRole, version, createdAt, updatedAt);
	}
}
