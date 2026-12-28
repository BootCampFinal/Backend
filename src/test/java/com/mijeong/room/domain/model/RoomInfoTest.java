package com.mijeong.room.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.global.error.FieldError;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class RoomInfoTest {

	private static final LocalDate START = LocalDate.of(2027, 2, 6);

	@Test
	void t07_이름만_적어도_된다() {
		RoomInfo info = RoomInfo.of("부산 2박", null, null, null);

		assertThat(info).isEqualTo(new RoomInfo("부산 2박", null, null, null));
	}

	@Test
	void t08_이름이_비었거나_공백뿐이면_안_된다() {
		assertThat(wrongFields("", null, null, null)).containsExactly("name");
		assertThat(wrongFields("   ", null, null, null)).containsExactly("name");
	}

	@Test
	void t09_이름은_30자까지_된다() {
		assertThatCode(() -> RoomInfo.of("가".repeat(30), null, null, null)).doesNotThrowAnyException();
		assertThatCode(() -> RoomInfo.of("😀".repeat(30), null, null, null)).doesNotThrowAnyException();
		assertThat(wrongFields("가".repeat(31), null, null, null)).containsExactly("name");
	}

	@Test
	void t10_t11_기간은_시작일을_포함해_30일까지_된다() {
		assertThatCode(() -> RoomInfo.of("부산", null, START, START)).doesNotThrowAnyException();
		assertThatCode(() -> RoomInfo.of("부산", null, START, START.plusDays(29))).doesNotThrowAnyException();
		assertThat(wrongFields("부산", null, START, START.plusDays(30))).containsExactly("endDate");
	}

	@Test
	void t12_종료일이_시작일보다_빠르면_안_된다() {
		assertThat(wrongFields("부산", null, START, START.minusDays(1))).containsExactly("endDate");
	}

	@Test
	void t13_시작일과_종료일은_함께_있어야_한다() {
		assertThat(wrongFields("부산", null, START, null)).containsExactly("endDate");
		assertThat(wrongFields("부산", null, null, START)).containsExactly("startDate");
	}

	@Test
	void DB에_담을_수_없는_해는_안_된다() {
		LocalDate far = LocalDate.of(10000, 1, 1);
		assertThat(wrongFields("부산", null, far, far)).containsExactly("startDate");
	}

	@Test
	void 앞뒤_공백을_지우고_빈_설명은_없는_것으로_본다() {
		RoomInfo info = RoomInfo.of("  부산 ", "  ", null, null);

		assertThat(info.name()).isEqualTo("부산");
		assertThat(info.description()).isNull();
	}

	@Test
	void 설명은_200자까지_된다() {
		assertThatCode(() -> RoomInfo.of("부산", "가".repeat(200), null, null)).doesNotThrowAnyException();
		assertThat(wrongFields("부산", "가".repeat(201), null, null)).containsExactly("description");
	}

	private static List<String> wrongFields(String name, String description, LocalDate start, LocalDate end) {
		BusinessException e = catchThrowableOfType(BusinessException.class,
				() -> RoomInfo.of(name, description, start, end));
		assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
		return e.getFieldErrors().stream().map(FieldError::field).toList();
	}
}
