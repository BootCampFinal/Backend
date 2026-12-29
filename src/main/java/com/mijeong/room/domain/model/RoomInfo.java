package com.mijeong.room.domain.model;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.FieldError;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** 회의실에 사람이 적는 값. 만들어졌으면 규칙을 지킨 것이다. */
public record RoomInfo(String name, @Nullable String description, @Nullable LocalDate startDate,
		@Nullable LocalDate endDate) {

	private static final int NAME_MAX = 30;
	private static final int DESCRIPTION_MAX = 200;
	/** 시작일을 포함한 날수. */
	private static final int DAYS_MAX = 30;

	/** 이름과 설명의 앞뒤 공백은 지우고, 빈 설명은 없는 것으로 본다. */
	public static RoomInfo of(String name, @Nullable String description, @Nullable LocalDate startDate,
			@Nullable LocalDate endDate) {
		String text = description == null ? "" : description.strip();
		RoomInfo info = new RoomInfo(name.strip(), text.isEmpty() ? null : text, startDate, endDate);
		List<FieldError> errors = info.findErrors();
		if (!errors.isEmpty()) {
			throw BusinessException.invalidInput(errors);
		}
		return info;
	}

	/**
	 * 보낸 칸만 바꾼다. 받은 것이 null이면 그 칸은 두고, 비어 있으면 비운다. 시작일과 종료일은 함께 보낸다.
	 */
	public RoomInfo change(@Nullable Optional<String> newName, @Nullable Optional<String> newDescription,
			@Nullable Optional<LocalDate> newStartDate, @Nullable Optional<LocalDate> newEndDate) {
		if ((newStartDate == null) != (newEndDate == null)) {
			String missing = newStartDate == null ? "startDate" : "endDate";
			throw BusinessException
					.invalidInput(List.of(new FieldError(missing, "시작일과 종료일은 함께 보내 주세요.")));
		}
		return of(newName == null ? name : newName.orElse(""),
				newDescription == null ? description : newDescription.orElse(null),
				newStartDate == null ? startDate : newStartDate.orElse(null),
				newEndDate == null ? endDate : newEndDate.orElse(null));
	}

	/** 시작일을 포함한 여행 일수. 날짜를 정하지 않았으면 0. */
	public int tripDays() {
		return startDate == null || endDate == null ? 0 : (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;
	}

	private List<FieldError> findErrors() {
		List<FieldError> errors = new ArrayList<>();
		if (name.isEmpty()) {
			errors.add(new FieldError("name", "이름을 입력해 주세요."));
		} else if (length(name) > NAME_MAX) {
			errors.add(new FieldError("name", "이름은 30자까지입니다."));
		}
		if (description != null && length(description) > DESCRIPTION_MAX) {
			errors.add(new FieldError("description", "설명은 200자까지입니다."));
		}
		findPeriodError(errors);
		return errors;
	}

	private void findPeriodError(List<FieldError> errors) {
		if (startDate == null && endDate == null) {
			return;
		}
		if (startDate == null) {
			errors.add(new FieldError("startDate", "시작일도 정해 주세요."));
		} else if (endDate == null) {
			errors.add(new FieldError("endDate", "종료일도 정해 주세요."));
		} else if (!canStore(startDate)) {
			errors.add(new FieldError("startDate", "날짜를 확인해 주세요."));
		} else if (!canStore(endDate)) {
			errors.add(new FieldError("endDate", "날짜를 확인해 주세요."));
		} else if (endDate.isBefore(startDate)) {
			errors.add(new FieldError("endDate", "종료일이 시작일보다 빠릅니다."));
		} else if (ChronoUnit.DAYS.between(startDate, endDate) >= DAYS_MAX) {
			errors.add(new FieldError("endDate", "여행 기간은 30일까지입니다."));
		}
	}

	/** DB의 DATE가 담을 수 있는 해. */
	private static boolean canStore(LocalDate date) {
		return date.getYear() >= 1000 && date.getYear() <= 9999;
	}

	/** 이모지도 DB처럼 한 글자로 센다. */
	private static int length(String text) {
		return text.codePointCount(0, text.length());
	}
}
