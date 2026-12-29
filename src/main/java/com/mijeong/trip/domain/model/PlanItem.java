package com.mijeong.trip.domain.model;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.FieldError;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * 날짜에 담은 후보지. 저장하기 전에는 id가 없다.
 *
 * @param dayNumber 몇 일차인지. 없으면 날짜 미정 칸
 * @param position 그날 안의 순서. 0부터
 * @param startTime 한국 시각. 순서와 상관없다
 */
public record PlanItem(@Nullable Long id, long roomId, long placeId, @Nullable Integer dayNumber, int position,
		@Nullable LocalTime startTime, @Nullable String memo, long createdBy, Instant createdAt, Instant updatedAt) {

	private static final int MEMO_MAX = 500;
	private static final Pattern TIME = Pattern.compile("([01][0-9]|2[0-3]):[0-5][0-9]");

	PlanItem placeAt(@Nullable Integer newDay, int newPosition, Instant now) {
		return new PlanItem(id, roomId, placeId, newDay, newPosition, startTime, memo, createdBy, createdAt, now);
	}

	PlanItem withNotes(@Nullable LocalTime newStartTime, @Nullable String newMemo, Instant now) {
		return new PlanItem(id, roomId, placeId, dayNumber, position, newStartTime, newMemo, createdBy, createdAt, now);
	}

	static LocalTime parseStartTime(String text) {
		if (!TIME.matcher(text).matches()) {
			throw invalid("startTime", "시각을 09:30처럼 적어 주세요.");
		}
		return LocalTime.parse(text);
	}

	/**
	 * 빈칸뿐이면 없는 것으로 본다. 그 밖에는 앞뒤 공백도 그대로 둔다. 쓰는 도중에 자동으로 저장되므로 지우면 화면의 글과
	 * 달라진다. 이모지도 DB처럼 한 글자로 센다.
	 */
	static @Nullable String checkMemo(String text) {
		if (text.isBlank()) {
			return null;
		}
		if (text.codePointCount(0, text.length()) > MEMO_MAX) {
			throw invalid("memo", "메모는 500자까지입니다.");
		}
		return text;
	}

	private static BusinessException invalid(String field, String reason) {
		return BusinessException.invalidInput(List.of(new FieldError(field, reason)));
	}
}
