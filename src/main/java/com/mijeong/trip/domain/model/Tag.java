package com.mijeong.trip.domain.model;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.FieldError;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** 후보지에 다는 태그. 저장하기 전에는 id가 없다. */
public record Tag(@Nullable Long id, long roomId, String name, TagCode code) {

	private static final int NAME_MAX = 10;

	/** 회의실을 만들 때 넣는 다섯 개. */
	public static List<Tag> createDefaults(long roomId) {
		return List.of(
				new Tag(null, roomId, "명소", TagCode.SIGHT),
				new Tag(null, roomId, "음식점", TagCode.FOOD),
				new Tag(null, roomId, "카페", TagCode.CAFE),
				new Tag(null, roomId, "쇼핑", TagCode.SHOP),
				new Tag(null, roomId, "기타", TagCode.ETC));
	}

	/** 직접 만드는 태그. 앞뒤 공백은 지운다. 이모지도 DB처럼 한 글자로 센다. */
	public static Tag create(long roomId, @Nullable String name) {
		String text = name == null ? "" : name.strip();
		if (text.isEmpty()) {
			throw invalidName("태그 이름을 입력해 주세요.");
		}
		if (text.codePointCount(0, text.length()) > NAME_MAX) {
			throw invalidName("태그 이름은 10자까지입니다.");
		}
		return new Tag(null, roomId, text, TagCode.CUSTOM);
	}

	/** 처음부터 있는 태그는 지울 수 없다 (T-33). */
	public boolean isDeletable() {
		return code == TagCode.CUSTOM;
	}

	private static BusinessException invalidName(String reason) {
		return BusinessException.invalidInput(List.of(new FieldError("name", reason)));
	}
}
