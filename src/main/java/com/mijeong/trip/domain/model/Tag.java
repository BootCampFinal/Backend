package com.mijeong.trip.domain.model;

import java.util.List;
import org.jspecify.annotations.Nullable;

/** 후보지에 다는 태그. 저장하기 전에는 id가 없다. */
public record Tag(@Nullable Long id, long roomId, String name, TagCode code) {

	/** 회의실을 만들 때 넣는 다섯 개. */
	public static List<Tag> createDefaults(long roomId) {
		return List.of(
				new Tag(null, roomId, "명소", TagCode.SIGHT),
				new Tag(null, roomId, "음식점", TagCode.FOOD),
				new Tag(null, roomId, "카페", TagCode.CAFE),
				new Tag(null, roomId, "쇼핑", TagCode.SHOP),
				new Tag(null, roomId, "기타", TagCode.ETC));
	}
}
