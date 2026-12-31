package com.mijeong;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

/** 배포한 서버처럼 http로 넘겨받는 요청을 진짜 서버에 보낸다. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "server.servlet.session.cookie.secure=true")
class DeploySettingsTest {

	@LocalServerPort
	int port;
	@Autowired
	JdbcTemplate jdbc;

	private final HttpClient http = HttpClient.newHttpClient();

	@Test
	void 로그인하지_않아도_서버가_켜졌는지만_알려_준다() throws Exception {
		HttpResponse<String> response = get("/actuator/health");
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.body()).contains("\"status\":\"UP\"").doesNotContain("components", "details");
	}

	@Test
	void 다른_관리_주소는_열리지_않는다() throws Exception {
		for (String path : List.of("/actuator", "/actuator/env", "/actuator/health/db", "/actuator/heapdump")) {
			assertThat(get(path).statusCode()).as(path).isEqualTo(401);
		}
	}

	@Test
	void 로그인_쿠키와_CSRF_쿠키에_모두_Secure가_붙는다() throws Exception {
		List<String> first = get("/api/me").headers().allValues("Set-Cookie");
		String csrf = first.stream().filter(cookie -> cookie.startsWith("XSRF-TOKEN=")).findFirst().orElseThrow();
		assertThat(csrf).contains("Secure").doesNotContain("HttpOnly");

		String token = csrf.substring("XSRF-TOKEN=".length(), csrf.indexOf(';'));
		String email = "deploy-test-" + UUID.randomUUID() + "@example.com";
		try {
			HttpResponse<String> signUp = http.send(request("/api/auth/signup")
					.header("Content-Type", "application/json")
					.header("Cookie", "XSRF-TOKEN=" + token)
					.header("X-XSRF-TOKEN", token)
					.POST(HttpRequest.BodyPublishers.ofString("""
							{"email":"%s","password":"travel-2027!","nickname":"영희"}""".formatted(email)))
					.build(), HttpResponse.BodyHandlers.ofString());
			assertThat(signUp.statusCode()).isEqualTo(200);
			assertThat(signUp.headers().allValues("Set-Cookie"))
					.anyMatch(cookie -> cookie.startsWith("SESSION="))
					.allMatch(cookie -> cookie.contains("Secure"));
		} finally {
			jdbc.update("DELETE FROM SPRING_SESSION WHERE PRINCIPAL_NAME IN (SELECT CAST(id AS CHAR) FROM users WHERE email = ?)",
					email);
			jdbc.update("DELETE FROM users WHERE email = ?", email);
		}
	}

	private HttpResponse<String> get(String path) throws Exception {
		return http.send(request(path).build(), HttpResponse.BodyHandlers.ofString());
	}

	private HttpRequest.Builder request(String path) {
		return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
	}
}
