package com.mijeong.user.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

/** 쿠키의 속성과 필터에서 난 오류처럼 MockMvc로 볼 수 없는 것을 실제 서버를 띄워 확인한다. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class AuthServerTest {

	@LocalServerPort
	int port;
	@Autowired
	JdbcTemplate jdbc;

	private final String email = "cookie-test-" + UUID.randomUUID() + "@example.com";

	@AfterEach
	void 만든_것을_지운다() {
		jdbc.update("DELETE FROM SPRING_SESSION WHERE PRINCIPAL_NAME IN (SELECT CAST(id AS CHAR) FROM users WHERE email = ?)",
				email);
		jdbc.update("DELETE FROM users WHERE email = ?", email);
	}

	@Test
	void 로그인_쿠키는_14일_남고_스크립트가_읽을_수_없고_CSRF_쿠키는_읽을_수_있다() throws Exception {
		try (HttpClient client = HttpClient.newHttpClient()) {
			String csrfCookie = setCookie(client.send(request("/api/me").build(), BodyHandlers.ofString()), "XSRF-TOKEN");
			assertThat(csrfCookie).doesNotContain("HttpOnly");
			String token = csrfCookie.substring("XSRF-TOKEN=".length(), csrfCookie.indexOf(';'));

			String body = """
					{"email": "%s", "password": "travel2027", "nickname": "영희"}""".formatted(email);
			HttpResponse<String> signUp = client.send(request("/api/auth/signup")
					.header("Content-Type", "application/json")
					.header("Cookie", "XSRF-TOKEN=" + token)
					.header("X-XSRF-TOKEN", token)
					.POST(BodyPublishers.ofString(body)).build(), BodyHandlers.ofString());

			assertThat(signUp.statusCode()).isEqualTo(200);
			assertThat(setCookie(signUp, "SESSION")).contains("Max-Age=1209600", "HttpOnly", "SameSite=Lax");
		}
	}

	@Test
	void 필터에서_막힌_이상한_주소도_공통_오류_모양으로_400이다() throws Exception {
		try (HttpClient client = HttpClient.newHttpClient()) {
			HttpResponse<String> response = client.send(request("/api//me").build(), BodyHandlers.ofString());

			assertThat(response.statusCode()).isEqualTo(400);
			assertThat(response.body()).contains("\"success\":false", "\"code\":\"INVALID_INPUT\"");
			assertThat(client.send(request("/error").build(), BodyHandlers.ofString()).statusCode()).isEqualTo(401);
		}
	}

	private HttpRequest.Builder request(String path) {
		return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
	}

	private static String setCookie(HttpResponse<?> response, String name) {
		return response.headers().allValues("Set-Cookie").stream().filter(c -> c.startsWith(name + "=")).findFirst()
				.orElseThrow();
	}
}
