package com.mijeong.trip.domain.model;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.FieldError;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** 후보지를 담는 폴더. 저장하기 전에는 id가 없다. */
public record Folder(@Nullable Long id, long roomId, String name, boolean isDefault, Instant createdAt,
		Instant updatedAt) {

	private static final int NAME_MAX = 30;

	/** 회의실마다 하나 있고 지울 수 없는 폴더. */
	public static Folder createDefault(long roomId, Instant now) {
		return new Folder(null, roomId, "기본", true, now, now);
	}

	public static Folder create(long roomId, @Nullable String name, Instant now) {
		return new Folder(null, roomId, checkName(name), false, now, now);
	}

	public Folder rename(@Nullable String newName, Instant now) {
		return new Folder(id, roomId, checkName(newName), isDefault, createdAt, now);
	}

	/** 앞뒤 공백은 지운다. 이모지도 DB처럼 한 글자로 센다. */
	private static String checkName(@Nullable String name) {
		String text = name == null ? "" : name.strip();
		if (text.isEmpty()) {
			throw invalidName("폴더 이름을 입력해 주세요.");
		}
		if (text.codePointCount(0, text.length()) > NAME_MAX) {
			throw invalidName("폴더 이름은 30자까지입니다.");
		}
		return text;
	}

	private static BusinessException invalidName(String reason) {
		return BusinessException.invalidInput(List.of(new FieldError("name", reason)));
	}
}
