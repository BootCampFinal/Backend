package com.mijeong.trip.domain.model;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** 후보지를 담는 폴더. 저장하기 전에는 id가 없다. */
public record Folder(@Nullable Long id, long roomId, String name, boolean isDefault, Instant createdAt,
		Instant updatedAt) {

	/** 회의실마다 하나 있고 지울 수 없는 폴더. */
	public static Folder createDefault(long roomId, Instant now) {
		return new Folder(null, roomId, "기본", true, now, now);
	}
}
