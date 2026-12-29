package com.mijeong.trip.domain.model;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.FieldError;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** 후보지. 저장하기 전에는 id가 없다. */
public record Place(@Nullable Long id, long roomId, long folderId, long tagId, String name, @Nullable String address,
		BigDecimal latitude, BigDecimal longitude, @Nullable String description, PlaceSource source,
		@Nullable Long publicPlaceId, long createdBy, Instant createdAt, Instant updatedAt) {

	private static final int NAME_MAX = 100;
	private static final int DESCRIPTION_MAX = 500;

	/** 이름, 주소, 좌표는 공공 자료의 값을 자르지 않고 그대로 쓴다 (T-28, T-66). */
	public static Place fromPublic(Folder folder, Tag tag, long publicPlaceId, String name, @Nullable String address,
			BigDecimal latitude, BigDecimal longitude, @Nullable String description, long createdBy, Instant now) {
		return new Place(null, folder.roomId(), folder.id(), tag.id(), name, address, latitude, longitude,
				checkDescription(description), PlaceSource.PUBLIC, publicPlaceId, createdBy, now, now);
	}

	/** 직접 찍은 핀. 주소는 없고, 위치 없는 후보지는 만들지 않는다 (T-81). */
	public static Place pin(Folder folder, Tag tag, @Nullable String name, @Nullable Double latitude,
			@Nullable Double longitude, @Nullable String description, long createdBy, Instant now) {
		return new Place(null, folder.roomId(), folder.id(), tag.id(), checkName(name), null,
				checkCoordinate("latitude", latitude, 90, "위도"), checkCoordinate("longitude", longitude, 180, "경도"),
				checkDescription(description), PlaceSource.PIN, null, createdBy, now, now);
	}

	public Place rename(String newName, Instant now) {
		return new Place(id, roomId, folderId, tagId, checkName(newName), address, latitude, longitude, description,
				source, publicPlaceId, createdBy, createdAt, now);
	}

	/** null이나 빈 값이면 설명을 지운다. */
	public Place describe(@Nullable String newDescription, Instant now) {
		return new Place(id, roomId, folderId, tagId, name, address, latitude, longitude,
				checkDescription(newDescription), source, publicPlaceId, createdBy, createdAt, now);
	}

	/** 위도와 경도는 함께 바꾼다 (T-31). 주소는 고치는 칸이 없어 그대로 둔다. */
	public Place moveTo(@Nullable Double newLatitude, @Nullable Double newLongitude, Instant now) {
		return new Place(id, roomId, folderId, tagId, name, address,
				checkCoordinate("latitude", newLatitude, 90, "위도"),
				checkCoordinate("longitude", newLongitude, 180, "경도"), description, source, publicPlaceId, createdBy,
				createdAt, now);
	}

	public Place putIn(Folder folder, Instant now) {
		return new Place(id, roomId, folder.id(), tagId, name, address, latitude, longitude, description, source,
				publicPlaceId, createdBy, createdAt, now);
	}

	public Place tag(Tag tag, Instant now) {
		return new Place(id, roomId, folderId, tag.id(), name, address, latitude, longitude, description, source,
				publicPlaceId, createdBy, createdAt, now);
	}

	/** 앞뒤 공백은 지운다. 이모지도 DB처럼 한 글자로 센다. */
	private static String checkName(@Nullable String name) {
		String text = name == null ? "" : name.strip();
		if (text.isEmpty()) {
			throw invalid("name", "이름을 입력해 주세요.");
		}
		if (text.codePointCount(0, text.length()) > NAME_MAX) {
			throw invalid("name", "이름은 100자까지입니다.");
		}
		return text;
	}

	private static BigDecimal checkCoordinate(String field, @Nullable Double value, int limit, String label) {
		if (value == null) {
			throw invalid(field, label + "를 정해 주세요.");
		}
		if (!(Math.abs(value) <= limit)) {
			throw invalid(field, label + "는 -" + limit + "부터 " + limit + "까지입니다.");
		}
		return BigDecimal.valueOf(value);
	}

	/** 앞뒤 공백은 지우고, 빈 설명은 없는 것으로 본다. 이모지도 DB처럼 한 글자로 센다. */
	private static @Nullable String checkDescription(@Nullable String description) {
		String text = description == null ? "" : description.strip();
		if (text.codePointCount(0, text.length()) > DESCRIPTION_MAX) {
			throw invalid("description", "설명은 500자까지입니다.");
		}
		return text.isEmpty() ? null : text;
	}

	private static BusinessException invalid(String field, String reason) {
		return BusinessException.invalidInput(List.of(new FieldError(field, reason)));
	}
}
