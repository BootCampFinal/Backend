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

	private static final int DESCRIPTION_MAX = 500;

	/** 이름, 주소, 좌표는 공공 자료의 값을 자르지 않고 그대로 쓴다 (T-28, T-66). */
	public static Place fromPublic(Folder folder, Tag tag, long publicPlaceId, String name, @Nullable String address,
			BigDecimal latitude, BigDecimal longitude, @Nullable String description, long createdBy, Instant now) {
		return new Place(null, folder.roomId(), folder.id(), tag.id(), name, address, latitude, longitude,
				checkDescription(description), PlaceSource.PUBLIC, publicPlaceId, createdBy, now, now);
	}

	/** 앞뒤 공백은 지우고, 빈 설명은 없는 것으로 본다. 이모지도 DB처럼 한 글자로 센다. */
	private static @Nullable String checkDescription(@Nullable String description) {
		String text = description == null ? "" : description.strip();
		if (text.codePointCount(0, text.length()) > DESCRIPTION_MAX) {
			throw BusinessException.invalidInput(List.of(new FieldError("description", "설명은 500자까지입니다.")));
		}
		return text.isEmpty() ? null : text;
	}
}
