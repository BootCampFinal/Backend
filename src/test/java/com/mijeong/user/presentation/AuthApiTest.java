package com.mijeong.user.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.mijeong.user.domain.model.DuplicateEmailException;
import com.mijeong.user.domain.model.SignUpInfo;
import com.mijeong.user.domain.model.User;
import com.mijeong.user.domain.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 세션과 CSRF까지 브라우저처럼 쿠키로 확인한다. 세션은 따로 커밋되므로 만든 이용자와 세션을 직접 지운다. */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class AuthApiTest {

	private static final String PASSWORD = "travel-2027!";

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	JsonMapper json;
	@Autowired
	UserRepository userRepository;

	/** 테스트마다 다르게 해서 개발 DB에 있는 이용자와 겹치지 않게 한다. */
	private final String email = "auth-test-" + UUID.randomUUID() + "@example.com";
	private final Browser browser = new Browser();

	@AfterEach
	void 만든_것을_지운다() {
		jdbc.update("DELETE FROM SPRING_SESSION WHERE PRINCIPAL_NAME IN (SELECT CAST(id AS CHAR) FROM users WHERE email = ?)",
				email);
		jdbc.update("DELETE FROM users WHERE email = ?", email);
	}

	@Test
	void 가입하면_바로_로그인되고_로그아웃했다가_다시_로그인된다() throws Exception {
		Result signUp = browser.signUp(email, PASSWORD, "영희");
		assertThat(signUp.status).isEqualTo(200);
		assertThat(signUp.body.at("/success").asBoolean()).isTrue();
		assertThat(signUp.body.at("/error").isNull()).isTrue();
		assertThat(signUp.body.at("/data/id").asLong()).isPositive();
		assertThat(signUp.body.at("/data/email").asString()).isEqualTo(email);
		assertThat(signUp.body.at("/data/nickname").asString()).isEqualTo("영희");
		assertThat(browser.me().body).isEqualTo(signUp.body);

		Result logout = browser.post("/api/auth/logout", null);
		assertThat(logout.status).isEqualTo(200);
		assertThat(logout.body.at("/data").isNull()).isTrue();
		browser.me().fails(401, "AUTH_REQUIRED");

		Result login = browser.login(email, PASSWORD);
		assertThat(login.status).isEqualTo(200);
		assertThat(login.body).isEqualTo(signUp.body);
		assertThat(browser.me().status).isEqualTo(200);
	}

	@Test
	void t01_t03_닉네임이_1자나_11자면_가입할_수_없다() throws Exception {
		for (String nickname : List.of("가", "가나다라마바사아자차카")) {
			Result result = browser.signUp(email, PASSWORD, nickname);
			result.fails(400, "INVALID_INPUT");
			assertThat(result.body.at("/error/fieldErrors/0/field").asString()).isEqualTo("nickname");
		}
		assertThat(userCount()).isZero();
	}

	@Test
	void t02_닉네임_10자로_가입된다() throws Exception {
		Result result = browser.signUp(email, PASSWORD, "가나다라마바사아자차");
		assertThat(result.status).isEqualTo(200);
	}

	@Test
	void t04_비밀번호가_7자면_안_되고_8자면_가입된다() throws Exception {
		browser.signUp(email, "abcd123", "영희").fails(400, "INVALID_INPUT");
		assertThat(browser.signUp(email, "abcd1234", "영희").status).isEqualTo(200);
	}

	@Test
	void t05_이미_가입한_이메일은_대문자와_공백이_달라도_안_된다() throws Exception {
		browser.signUp(email, PASSWORD, "영희");

		new Browser().signUp(email, PASSWORD, "철수").fails(409, "CONFLICT");
		new Browser().signUp(" " + email.toUpperCase() + " ", PASSWORD, "철수").fails(409, "CONFLICT");
		assertThat(userCount()).isOne();
	}

	@Test
	void t05_같은_이메일로_동시에_가입하면_한_명만_된다() throws Exception {
		CyclicBarrier together = new CyclicBarrier(2);
		Callable<Result> signUp = () -> {
			Browser each = new Browser();
			each.me();
			together.await();
			return each.signUp(email, PASSWORD, "영희");
		};
		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			var first = pool.submit(signUp);
			var second = pool.submit(signUp);
			assertThat(List.of(first.get().status, second.get().status)).containsExactlyInAnyOrder(200, 409);
		}
		assertThat(userCount()).isOne();
	}

	@Test
	void t06_없는_이메일과_틀린_비밀번호의_응답이_똑같다() throws Exception {
		browser.signUp(email, PASSWORD, "영희");

		Result wrongPassword = new Browser().login(email, "wrong-password");
		Result noEmail = new Browser().login("nobody-" + email, PASSWORD);

		wrongPassword.fails(401, "LOGIN_FAILED");
		noEmail.fails(401, "LOGIN_FAILED");
		assertThat(noEmail.body).isEqualTo(wrongPassword.body);
	}

	@Test
	void 비밀번호가_없는_이용자는_비밀번호로_로그인할_수_없다() throws Exception {
		jdbc.update("INSERT INTO users (email, nickname) VALUES (?, '소셜')", email);

		browser.login(email, "dummy").fails(401, "LOGIN_FAILED");
	}

	@Test
	void 아주_긴_비밀번호로_로그인해도_서버_오류가_나지_않는다() throws Exception {
		browser.signUp(email, PASSWORD, "영희");

		new Browser().login(email, "가".repeat(1000)).fails(401, "LOGIN_FAILED");
	}

	@Test
	void 공백만_있는_비밀번호로_가입해도_다시_로그인된다() throws Exception {
		String spaces = " ".repeat(8);
		assertThat(browser.signUp(email, spaces, "영희").status).isEqualTo(200);

		assertThat(new Browser().login(email, spaces).status).isEqualTo(200);
	}

	@Test
	void 비밀번호_72바이트_뒤에_덧붙이면_로그인되지_않는다() throws Exception {
		String longest = "a".repeat(72);
		browser.signUp(email, longest, "영희");

		assertThat(new Browser().login(email, longest).status).isEqualTo(200);
		new Browser().login(email, longest + "b").fails(401, "LOGIN_FAILED");
	}

	@Test
	void t05_확인을_지나친_같은_이메일도_DB에서_막히고_로그에_이메일이_남지_않는다(CapturedOutput output) {
		SignUpInfo info = SignUpInfo.of(email, PASSWORD, "영희");
		userRepository.add(User.signUp(info, "hash", Instant.now()));

		assertThatThrownBy(() -> userRepository.add(User.signUp(info, "hash", Instant.now())))
				.isInstanceOf(DuplicateEmailException.class);
		assertThat(output.getAll()).doesNotContain(email);
	}

	@Test
	void 이메일을_대문자로_적어도_로그인된다() throws Exception {
		browser.signUp(email, PASSWORD, "영희");

		assertThat(new Browser().login(" " + email.toUpperCase(), PASSWORD).status).isEqualTo(200);
	}

	@Test
	void 로그인하지_않으면_401이고_CSRF_쿠키는_받는다() throws Exception {
		browser.me().fails(401, "AUTH_REQUIRED");

		assertThat(browser.cookies).containsKey("XSRF-TOKEN").doesNotContainKey("SESSION");
		browser.post("/api/auth/logout", null).fails(401, "AUTH_REQUIRED");
		browser.get("/api/no-such-api").fails(401, "AUTH_REQUIRED");
	}

	@Test
	void CSRF_토큰이_없거나_틀리면_403이고_로그인은_그대로다() throws Exception {
		browser.signUp(email, PASSWORD, "영희");

		browser.send(post("/api/auth/logout")).fails(403, "FORBIDDEN");
		browser.send(post("/api/auth/logout").header("X-XSRF-TOKEN", "wrong")).fails(403, "FORBIDDEN");
		assertThat(browser.me().status).isEqualTo(200);

		new Browser().send(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.fails(403, "FORBIDDEN");
	}

	@Test
	void 로그인할_때마다_세션과_CSRF_토큰이_새로_바뀌고_옛_세션은_끊긴다() throws Exception {
		browser.signUp(email, PASSWORD, "영희");
		Browser old = new Browser();
		old.cookies.putAll(browser.cookies);

		browser.login(email, PASSWORD);

		assertThat(browser.cookies.get("SESSION")).isNotEqualTo(old.cookies.get("SESSION"));
		assertThat(browser.cookies.get("XSRF-TOKEN")).isNotEqualTo(old.cookies.get("XSRF-TOKEN"));
		assertThat(browser.me().status).isEqualTo(200);
		old.me().fails(401, "AUTH_REQUIRED");
	}

	@Test
	void 로그아웃해도_다른_기기의_로그인은_남는다() throws Exception {
		browser.signUp(email, PASSWORD, "영희");
		Browser phone = new Browser();
		phone.login(email, PASSWORD);

		browser.post("/api/auth/logout", null);

		assertThat(phone.me().status).isEqualTo(200);
	}

	/** 쿠키의 수명과 속성은 실제 서버에서만 붙으므로 AuthServerTest에서 본다. */
	@Test
	void 세션은_DB에_이용자_번호로_14일_동안_남는다() throws Exception {
		Result signUp = browser.signUp(email, PASSWORD, "영희");

		assertThat(jdbc.queryForObject("SELECT MAX_INACTIVE_INTERVAL FROM SPRING_SESSION WHERE PRINCIPAL_NAME = ?",
				Integer.class, signUp.body.at("/data/id").asString())).isEqualTo(1_209_600);
	}

	@Test
	void 비밀번호_원문이_DB와_로그에_남지_않는다(CapturedOutput output) throws Exception {
		Result signUp = browser.signUp(email, PASSWORD, "영희");
		new Browser().signUp(email, PASSWORD, "영희");
		new Browser().signUp(email, PASSWORD, "가");
		new Browser().login(email, PASSWORD);
		new Browser().login(email, PASSWORD + "x");

		assertThat(jdbc.queryForObject("SELECT password_hash FROM users WHERE email = ?", String.class, email))
				.startsWith("$2").doesNotContain(PASSWORD);
		List<byte[]> attributes = jdbc.queryForList("""
				SELECT a.ATTRIBUTE_BYTES FROM SPRING_SESSION_ATTRIBUTES a
				JOIN SPRING_SESSION s ON s.PRIMARY_ID = a.SESSION_PRIMARY_ID WHERE s.PRINCIPAL_NAME = ?""",
				byte[].class, signUp.body.at("/data/id").asString());
		assertThat(attributes).isNotEmpty().allSatisfy(bytes -> assertThat(new String(bytes, StandardCharsets.ISO_8859_1))
				.doesNotContain(PASSWORD, email, "$2a$"));
		assertThat(output.getAll()).doesNotContain(PASSWORD);
	}

	@Test
	void 칸이_없거나_JSON이_깨지면_400이다() throws Exception {
		browser.me();
		Result missing = browser.post("/api/auth/signup", "{}");
		missing.fails(400, "INVALID_INPUT");
		assertThat(missing.body.at("/error/fieldErrors").size()).isEqualTo(3);
		browser.post("/api/auth/login", "{").fails(400, "INVALID_INPUT");
		browser.get("/api/auth/login").fails(401, "AUTH_REQUIRED");
	}

	@Test
	void 로그인한_뒤_없는_주소는_404다() throws Exception {
		browser.signUp(email, PASSWORD, "영희");

		browser.get("/api/no-such-api").fails(404, "NOT_FOUND");
	}

	@Test
	void 세션은_남았는데_이용자가_없으면_401이다() throws Exception {
		Result signUp = browser.signUp(email, PASSWORD, "영희");
		jdbc.update("DELETE FROM users WHERE email = ?", email);

		try {
			browser.me().fails(401, "AUTH_REQUIRED");
		} finally {
			jdbc.update("DELETE FROM SPRING_SESSION WHERE PRINCIPAL_NAME = ?", signUp.body.at("/data/id").asString());
		}
	}

	private int userCount() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email);
	}

	/** 쿠키를 기억하고, 화면처럼 XSRF-TOKEN 쿠키를 헤더로 옮겨 보낸다. */
	private class Browser {

		private final Map<String, String> cookies = new LinkedHashMap<>();

		Result signUp(String email, String password, String nickname) throws Exception {
			return postJson("/api/auth/signup", Map.of("email", email, "password", password, "nickname", nickname));
		}

		Result login(String email, String password) throws Exception {
			return postJson("/api/auth/login", Map.of("email", email, "password", password));
		}

		Result me() throws Exception {
			return get("/api/me");
		}

		Result get(String path) throws Exception {
			return send(MockMvcRequestBuilders.get(path));
		}

		Result postJson(String path, Map<String, String> body) throws Exception {
			if (!cookies.containsKey("XSRF-TOKEN")) {
				me();
			}
			return post(path, json.writeValueAsString(body));
		}

		Result post(String path, String body) throws Exception {
			MockHttpServletRequestBuilder request = MockMvcRequestBuilders
					.post(path).header("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN"));
			if (body != null) {
				request.contentType(MediaType.APPLICATION_JSON).content(body);
			}
			return send(request);
		}

		Result send(MockHttpServletRequestBuilder request) throws Exception {
			if (!cookies.isEmpty()) {
				request.cookie(cookies.entrySet().stream().map(c -> new Cookie(c.getKey(), c.getValue()))
						.toArray(Cookie[]::new));
			}
			MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
			for (Cookie cookie : response.getCookies()) {
				if (cookie.getMaxAge() == 0) {
					cookies.remove(cookie.getName());
				} else {
					cookies.put(cookie.getName(), cookie.getValue());
				}
			}
			return new Result(response.getStatus(),
					json.readTree(response.getContentAsString(StandardCharsets.UTF_8)));
		}
	}

	private record Result(int status, JsonNode body) {

		void fails(int status, String code) {
			assertThat(this.status).isEqualTo(status);
			assertThat(body.at("/success").asBoolean()).isFalse();
			assertThat(body.at("/data").isNull()).isTrue();
			assertThat(body.at("/error/code").asString()).isEqualTo(code);
			assertThat(body.at("/error/details").isNull()).isTrue();
		}
	}
}
