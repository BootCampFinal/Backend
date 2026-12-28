package com.mijeong.user.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.global.error.FieldError;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SignUpInfoTest {

	private static final String EMAIL = "younghee@example.com";
	private static final String PASSWORD = "travel2027";

	@Test
	void t01_닉네임_1자는_안_된다() {
		assertThat(wrongFields(EMAIL, PASSWORD, "가")).containsExactly("nickname");
	}

	@ParameterizedTest
	@ValueSource(strings = { "영희", "가나다라마바사아자차" })
	void t02_닉네임_2자와_10자는_된다(String nickname) {
		assertThat(SignUpInfo.of(EMAIL, PASSWORD, nickname).nickname()).isEqualTo(nickname);
	}

	@Test
	void t03_닉네임_11자는_안_된다() {
		assertThat(wrongFields(EMAIL, PASSWORD, "가나다라마바사아자차카")).containsExactly("nickname");
	}

	@Test
	void t04_비밀번호는_7자는_안_되고_8자는_된다() {
		assertThat(wrongFields(EMAIL, "a".repeat(7), "영희")).containsExactly("password");
		assertThatCode(() -> SignUpInfo.of(EMAIL, "a".repeat(8), "영희")).doesNotThrowAnyException();
	}

	@Test
	void 비밀번호는_72바이트까지_된다() {
		assertThatCode(() -> SignUpInfo.of(EMAIL, "a".repeat(72), "영희")).doesNotThrowAnyException();
		assertThatCode(() -> SignUpInfo.of(EMAIL, "가".repeat(24), "영희")).doesNotThrowAnyException();
		assertThat(wrongFields(EMAIL, "a".repeat(73), "영희")).containsExactly("password");
		assertThat(wrongFields(EMAIL, "가".repeat(25), "영희")).containsExactly("password");
	}

	@Test
	void 이메일과_닉네임만_앞뒤_공백을_지우고_이메일은_소문자로_바꾼다() {
		SignUpInfo info = SignUpInfo.of("  YoungHee@Example.com ", " travel2027 ", "  영희 ");

		assertThat(info.email()).isEqualTo(EMAIL);
		assertThat(info.nickname()).isEqualTo("영희");
		assertThat(info.password()).isEqualTo(" travel2027 ");
	}

	@Test
	void 공백을_지우고_닉네임_길이를_센다() {
		assertThat(wrongFields(EMAIL, PASSWORD, "   ")).containsExactly("nickname");
		assertThat(wrongFields(EMAIL, PASSWORD, " 가 ")).containsExactly("nickname");
	}

	@Test
	void 이모지는_한_글자로_센다() {
		assertThat(wrongFields(EMAIL, PASSWORD, "😀")).containsExactly("nickname");
		assertThatCode(() -> SignUpInfo.of(EMAIL, PASSWORD, "😀".repeat(10))).doesNotThrowAnyException();
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "younghee", "younghee@", "@example.com", "younghee@example", "young hee@example.com" })
	void 이메일_형식이_아니면_안_된다(String email) {
		assertThat(wrongFields(email, PASSWORD, "영희")).containsExactly("email");
	}

	@Test
	void 이메일은_255자까지_된다() {
		String domain = "@example.com";
		assertThatCode(() -> SignUpInfo.of("a".repeat(255 - domain.length()) + domain, PASSWORD, "영희"))
				.doesNotThrowAnyException();
		assertThat(wrongFields("a".repeat(256 - domain.length()) + domain, PASSWORD, "영희")).containsExactly("email");
	}

	@Test
	void 틀린_칸을_한_번에_모두_알려_준다() {
		assertThat(wrongFields("x", "x", "x")).containsExactly("email", "password", "nickname");
	}

	@Test
	void 글자로_바꿔도_비밀번호가_보이지_않는다() {
		assertThat(SignUpInfo.of(EMAIL, PASSWORD, "영희").toString()).doesNotContain(PASSWORD);
	}

	private static List<String> wrongFields(String email, String password, String nickname) {
		BusinessException e = catchThrowableOfType(BusinessException.class,
				() -> SignUpInfo.of(email, password, nickname));
		assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
		return e.getFieldErrors().stream().map(FieldError::field).toList();
	}
}
