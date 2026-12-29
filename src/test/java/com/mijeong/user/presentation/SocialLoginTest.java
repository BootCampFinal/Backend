package com.mijeong.user.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** 카카오와 구글 대신 가짜 제공자를 띄워, 브라우저처럼 주소를 따라가며 로그인한다. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ExtendWith(OutputCaptureExtension.class)
class SocialLoginTest {

	/** 인가 코드를 토큰으로 그대로 돌려주고, 그 토큰의 계정 정보를 돌려준다. */
	private static final Map<String, String> ACCOUNTS = new ConcurrentHashMap<>();
	private static final HttpServer PROVIDER = startProvider();

	@DynamicPropertySource
	static void 가짜_제공자를_쓴다(DynamicPropertyRegistry registry) {
		String base = "http://127.0.0.1:" + PROVIDER.getAddress().getPort();
		for (String name : List.of("kakao", "google")) {
			String prefix = "mijeong.social." + name + ".";
			registry.add(prefix + "client-id", () -> name + "-id");
			registry.add(prefix + "client-secret", () -> name + "-secret");
			registry.add(prefix + "authorization-uri", () -> base + "/authorize");
			registry.add(prefix + "token-uri", () -> base + "/token");
			registry.add(prefix + "user-info-uri", () -> base + "/me");
		}
	}

	@LocalServerPort
	int port;
	@Autowired
	JdbcTemplate jdbc;

	private final HttpClient client = HttpClient.newHttpClient();
	private final String run = UUID.randomUUID().toString().substring(0, 8);
	private final long firstId = ThreadLocalRandom.current().nextLong(1_000_000_000L, 9_000_000_000L);
	private final List<String> providerIds = new ArrayList<>();
	private final List<String> emails = new ArrayList<>();

	@AfterAll
	static void 가짜_제공자를_끈다() {
		PROVIDER.stop(0);
	}

	@AfterEach
	void 만든_것을_지운다() {
		List<Long> users = new ArrayList<>();
		providerIds.forEach(id -> users.addAll(jdbc.queryForList(
				"SELECT user_id FROM social_accounts WHERE provider_user_id = ?", Long.class, id)));
		emails.forEach(email -> users.addAll(jdbc.queryForList("SELECT id FROM users WHERE email = ?", Long.class, email)));
		users.forEach(id -> {
			jdbc.update("DELETE FROM SPRING_SESSION WHERE PRINCIPAL_NAME = ?", String.valueOf(id));
			jdbc.update("DELETE FROM users WHERE id = ?", id);
		});
		client.close();
	}

	@Test
	void 로그인을_시작하면_화면_주소로_돌아오게_해서_제공자에게_보낸다() throws Exception {
		Map<String, String> kakao = query(start("kakao").headers().firstValue("Location").orElseThrow());
		assertThat(kakao).containsEntry("client_id", "kakao-id").containsEntry("response_type", "code")
				.containsEntry("redirect_uri", "http://localhost:3000/login/oauth2/code/kakao")
				.containsKey("state").doesNotContainKeys("scope", "client_secret");

		Map<String, String> google = query(start("google").headers().firstValue("Location").orElseThrow());
		assertThat(google).containsEntry("redirect_uri", "http://localhost:3000/login/oauth2/code/google")
				.containsEntry("scope", "profile email");
	}

	@Test
	void 모르는_서비스는_오류_화면_대신_로그인_화면으로_돌려보낸다() throws Exception {
		HttpResponse<String> response = get("/oauth2/authorization/naver", null);

		assertThat(response.headers().firstValue("Location")).contains("http://localhost:3000/login?error=LOGIN_FAILED");
	}

	@Test
	void 로그인_전에_생긴_세션은_10분만_남고_로그인한_세션은_14일_남는다() throws Exception {
		String started = session(start("kakao"));
		assertThat(lifetime(started)).isEqualTo(600);

		Login login = login("kakao", kakao(id(), "영희", null, false));
		assertThat(lifetime(login.cookie())).isEqualTo(1_209_600);

		// 로그인한 사람이 다시 시작해도 그 세션은 줄지 않는다
		get("/oauth2/authorization/google", login.cookie());
		assertThat(lifetime(login.cookie())).isEqualTo(1_209_600);
		assertThat(status("/api/rooms", login.cookie())).isEqualTo(200);
		jdbc.update("DELETE FROM SPRING_SESSION WHERE SESSION_ID = ?", sessionId(started));
	}

	@Test
	void 실패하면_원인을_로그에_남기고_받은_값으로_줄을_만들지_않는다(CapturedOutput output) throws Exception {
		HttpResponse<String> start = start("kakao");
		String state = query(start.headers().firstValue("Location").orElseThrow()).get("state");

		get("/login/oauth2/code/kakao?error=" + encode("access_denied\n가짜 줄") + "&state=" + encode(state),
				session(start));

		assertThat(output).contains("소셜 로그인 실패: /login/oauth2/code/kakao access_denied?????");
	}

	@Test
	void 카카오_첫_로그인은_가입하고_두_번째는_같은_계정이다() throws Exception {
		String id = id();
		String email = email();

		Login first = login("kakao", kakao(id, "영희", email, true));

		assertThat(first.location()).isEqualTo("http://localhost:3000/login");
		assertThat(status("/api/rooms", first.cookie())).isEqualTo(200);
		long userId = userId("KAKAO", id);
		assertThat(user(userId)).containsEntry("email", email).containsEntry("nickname", "영희")
				.containsEntry("password_hash", null);
		assertThat(principal(userId)).isEqualTo(1);

		// 소셜 이름과 이메일이 바뀌어도 회원 번호가 같으면 같은 사람이고, 우리 값은 그대로다
		Login second = login("kakao", kakao(id, "바꾼이름", email(), true));

		assertThat(second.location()).isEqualTo("http://localhost:3000/login");
		assertThat(userId("KAKAO", id)).isEqualTo(userId);
		assertThat(user(userId)).containsEntry("nickname", "영희").containsEntry("email", email);
		assertThat(principal(userId)).isEqualTo(2);
	}

	@Test
	void 구글_첫_로그인과_두_번째_로그인이_같은_계정이다() throws Exception {
		String id = id();
		String email = email();

		Login first = login("google", google(id, "철수", email.toUpperCase(), true));
		long userId = userId("GOOGLE", id);
		login("google", google(id, "철수", email, true));

		assertThat(first.location()).isEqualTo("http://localhost:3000/login");
		assertThat(status("/api/rooms", first.cookie())).isEqualTo(200);
		assertThat(userId("GOOGLE", id)).isEqualTo(userId);
		assertThat(user(userId)).containsEntry("email", email);
	}

	@Test
	void t57_이름이_11자면_앞_10자이고_없거나_2자가_안_되면_임시_닉네임이다() throws Exception {
		String longName = id();
		String noName = id();
		String shortName = id();
		login("google", google(longName, "가나다라마바사아자차카", null, false));
		login("kakao", "{\"id\": %s}".formatted(noName));
		login("kakao", kakao(shortName, " 김 ", null, false));

		assertThat(user(userId("GOOGLE", longName))).containsEntry("nickname", "가나다라마바사아자차");
		assertThat((String) user(userId("KAKAO", noName)).get("nickname")).matches("여행자\\d{4}");
		assertThat((String) user(userId("KAKAO", shortName)).get("nickname")).matches("여행자\\d{4}");
	}

	@Test
	void 이메일을_주지_않거나_확인되지_않았으면_저장하지_않고_가입한다() throws Exception {
		String unverified = id();
		String unverifiedKakao = id();
		String taken = email();
		signUp(taken);

		assertThat(login("google", google(unverified, "민수", taken, false)).location())
				.isEqualTo("http://localhost:3000/login");
		assertThat(login("kakao", kakao(unverifiedKakao, "지수", taken, false)).location())
				.isEqualTo("http://localhost:3000/login");

		assertThat(user(userId("GOOGLE", unverified))).containsEntry("email", null);
		assertThat(user(userId("KAKAO", unverifiedKakao))).containsEntry("email", null);
	}

	@Test
	void 같은_이메일로_이미_가입했으면_만들지_않고_CONFLICT로_돌려보낸다() throws Exception {
		String email = email();
		signUp(email);
		String id = id();

		Login login = login("google", google(id, "철수", email, true));

		assertThat(login.location()).isEqualTo("http://localhost:3000/login?error=CONFLICT");
		assertThat(status("/api/rooms", login.cookie())).isEqualTo(401);
		assertThat(accounts(id)).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email)).isOne();
	}

	@Test
	void 취소하거나_제공자가_실패하면_로그인_화면으로_돌아오고_아무것도_만들지_않는다() throws Exception {
		HttpResponse<String> start = start("kakao");
		String state = query(start.headers().firstValue("Location").orElseThrow()).get("state");
		HttpResponse<String> cancel = get("/login/oauth2/code/kakao?error=access_denied&state=" + encode(state),
				session(start));
		assertThat(cancel.headers().firstValue("Location")).contains("http://localhost:3000/login?error=LOGIN_FAILED");

		// 가짜 제공자에 없는 코드라 계정 정보 요청이 실패한다
		assertThat(callback("google", "unknown").location())
				.isEqualTo("http://localhost:3000/login?error=LOGIN_FAILED");

		HttpResponse<String> forged = get("/login/oauth2/code/kakao?code=x&state=forged", null);
		assertThat(forged.headers().firstValue("Location")).contains("http://localhost:3000/login?error=LOGIN_FAILED");
	}

	@Test
	void 같은_계정의_첫_로그인이_동시에_와도_이용자는_하나다() throws Exception {
		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			for (int round = 0; round < 10; round++) {
				String id = id();
				// 이메일이 있으면 users에서, 없으면 social_accounts에서 겹침이 막힌다
				String account = round % 2 == 0 ? kakao(id, "영희", email(), true) : kakao(id, "영희", null, false);
				String code = UUID.randomUUID().toString();
				ACCOUNTS.put(code, account);
				HttpResponse<String> first = start("kakao");
				HttpResponse<String> second = start("kakao");

				List<Future<Login>> logins = pool.invokeAll(List.of(() -> finish("kakao", code, first),
						() -> finish("kakao", code, second)));

				for (Future<Login> login : logins) {
					assertThat(login.get().location()).isEqualTo("http://localhost:3000/login");
				}
				assertThat(accounts(id)).isOne();
				assertThat(principal(userId("KAKAO", id))).isEqualTo(2);
			}
		}
	}

	@Test
	void 소셜로_가입한_이메일은_비밀번호_로그인과_가입에_쓸_수_없다() throws Exception {
		String email = email();
		login("google", google(id(), "철수", email, true));

		assertThat(post("/api/auth/login", "{\"email\": \"%s\", \"password\": \"travel2027\"}".formatted(email))
				.statusCode()).isEqualTo(401);
		assertThat(signUpStatus(email)).isEqualTo(409);
	}

	private record Login(String location, String cookie) {
	}

	private Login login(String provider, String account) throws Exception {
		String code = UUID.randomUUID().toString();
		ACCOUNTS.put(code, account);
		return callback(provider, code);
	}

	private Login callback(String provider, String code) throws Exception {
		return finish(provider, code, start(provider));
	}

	private Login finish(String provider, String code, HttpResponse<String> start) throws Exception {
		String state = query(start.headers().firstValue("Location").orElseThrow()).get("state");
		String before = session(start);
		HttpResponse<String> end = get("/login/oauth2/code/" + provider + "?code=" + code + "&state=" + encode(state),
				before);
		String after = session(end);
		String location = end.headers().firstValue("Location").orElseThrow();
		if (location.endsWith("/login")) {
			// 로그인하기 전의 세션 번호를 이어 쓰지 않는다 (세션 고정 공격). 새 쿠키가 와야 하고, 옛 쿠키로는 들어갈 수 없다
			assertThat(after).isNotNull().isNotEqualTo(before);
			assertThat(status("/api/rooms", before)).isEqualTo(401);
		}
		return new Login(location, after == null ? before : after);
	}

	private HttpResponse<String> start(String provider) throws Exception {
		HttpResponse<String> response = get("/oauth2/authorization/" + provider, null);
		assertThat(response.statusCode()).isEqualTo(302);
		return response;
	}

	private HttpRequest.Builder request(String path) {
		return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
	}

	private HttpResponse<String> get(String path, String cookie) throws Exception {
		HttpRequest.Builder request = request(path);
		if (cookie != null) {
			request.header("Cookie", cookie);
		}
		return client.send(request.build(), BodyHandlers.ofString());
	}

	private int status(String path, String cookie) throws Exception {
		return get(path, cookie).statusCode();
	}

	private HttpResponse<String> post(String path, String body) throws Exception {
		return client.send(request(path).header("Content-Type", "application/json").header("Cookie", "XSRF-TOKEN=t")
				.header("X-XSRF-TOKEN", "t").POST(HttpRequest.BodyPublishers.ofString(body)).build(),
				BodyHandlers.ofString());
	}

	private void signUp(String email) throws Exception {
		assertThat(signUpStatus(email)).isEqualTo(200);
	}

	private int signUpStatus(String email) throws Exception {
		return post("/api/auth/signup",
				"{\"email\": \"%s\", \"password\": \"travel2027\", \"nickname\": \"먼저\"}".formatted(email)).statusCode();
	}

	private static String session(HttpResponse<String> response) {
		return response.headers().allValues("Set-Cookie").stream()
				.filter(cookie -> cookie.startsWith("SESSION=") && !cookie.startsWith("SESSION=;"))
				.map(cookie -> cookie.substring(0, cookie.indexOf(';')))
				.reduce((first, last) -> last).orElse(null);
	}

	private String id() {
		String id = String.valueOf(firstId + providerIds.size());
		providerIds.add(id);
		return id;
	}

	private String email() {
		String email = "social-" + run + "-" + emails.size() + "@example.com";
		emails.add(email);
		return email;
	}

	private long userId(String provider, String providerUserId) {
		return jdbc.queryForObject("SELECT user_id FROM social_accounts WHERE provider = ? AND provider_user_id = ?",
				Long.class, provider, providerUserId);
	}

	private int accounts(String providerUserId) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM social_accounts WHERE provider_user_id = ?", Integer.class,
				providerUserId);
	}

	private Map<String, Object> user(long userId) {
		return jdbc.queryForMap("SELECT email, nickname, password_hash FROM users WHERE id = ?", userId);
	}

	/** 그 이용자로 로그인한 세션 수. */
	private int principal(long userId) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM SPRING_SESSION WHERE PRINCIPAL_NAME = ?", Integer.class,
				String.valueOf(userId));
	}

	private static String sessionId(String cookie) {
		return new String(Base64.getDecoder().decode(cookie.substring("SESSION=".length())), StandardCharsets.UTF_8);
	}

	private int lifetime(String cookie) {
		return jdbc.queryForObject("SELECT MAX_INACTIVE_INTERVAL FROM SPRING_SESSION WHERE SESSION_ID = ?",
				Integer.class, sessionId(cookie));
	}

	private static String kakao(String id, String name, String email, boolean verified) {
		return """
				{"id": %s, "kakao_account": {"email": %s, "is_email_valid": true, "is_email_verified": %s,
				"profile": {"nickname": "%s"}}}""".formatted(id, quote(email), verified, name);
	}

	private static String google(String id, String name, String email, boolean verified) {
		return """
				{"sub": "%s", "name": "%s", "email": %s, "email_verified": %s}""".formatted(id, name, quote(email), verified);
	}

	private static String quote(String text) {
		return text == null ? "null" : "\"" + text + "\"";
	}

	private static Map<String, String> query(String location) {
		return Arrays.stream(URI.create(location).getRawQuery().split("&")).map(pair -> pair.split("=", 2))
				.collect(Collectors.toMap(pair -> pair[0], pair -> URLDecoder.decode(pair[1], StandardCharsets.UTF_8)));
	}

	private static String encode(String text) {
		return URLEncoder.encode(text, StandardCharsets.UTF_8);
	}

	private static HttpServer startProvider() {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
			server.createContext("/token", exchange -> {
				String form = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
				String code = Arrays.stream(form.split("&")).filter(pair -> pair.startsWith("code=")).findFirst()
						.orElseThrow().substring(5);
				reply(exchange, 200, "{\"access_token\": \"%s\", \"token_type\": \"bearer\"}".formatted(code));
			});
			server.createContext("/me", exchange -> {
				String token = exchange.getRequestHeaders().getFirst("Authorization").substring("Bearer ".length());
				String account = ACCOUNTS.get(token);
				reply(exchange, account == null ? 500 : 200, account == null ? "{}" : account);
			});
			server.setExecutor(Executors.newCachedThreadPool(task -> {
				Thread thread = new Thread(task);
				thread.setDaemon(true);
				return thread;
			}));
			server.start();
			return server;
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void reply(HttpExchange exchange, int status, String json) throws IOException {
		byte[] body = json.getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", "application/json");
		exchange.sendResponseHeaders(status, body.length);
		exchange.getResponseBody().write(body);
		exchange.close();
	}
}
