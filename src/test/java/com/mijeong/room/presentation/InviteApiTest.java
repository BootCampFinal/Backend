package com.mijeong.room.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.mijeong.RoomTestData;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 영희가 만든 회의실에 지수가 들어온다. 링크의 7일을 재려고 시각을 멈춰 둔다. */
@SpringBootTest
@AutoConfigureMockMvc
class InviteApiTest {

	private static final Instant CREATED = Instant.parse("2026-12-01T00:00:00Z");
	private static final Instant EXPIRES = CREATED.plus(Duration.ofDays(7));

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	JsonMapper json;
	@Autowired
	TransactionTemplate transaction;
	@MockitoBean
	Clock clock;

	private RoomTestData data;
	private long younghee;
	private long jisu;
	private long roomId;
	private String code;

	@BeforeEach
	void 회의실을_만든다() throws Exception {
		given(clock.instant()).willReturn(CREATED);
		data = new RoomTestData(jdbc);
		younghee = data.user("영희");
		jisu = data.user("지수");
		roomId = send(post("/api/rooms").with(csrfToken()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\": \"부산 2박\", \"description\": \"비밀 여행\"}"), younghee).body.at("/data/id").asLong();
		code = jdbc.queryForObject("SELECT code FROM invites WHERE room_id = ?", String.class, roomId);
	}

	@AfterEach
	void 만든_것을_지운다() {
		data.clear();
	}

	@Test
	void 일행은_모두_링크를_보고_일행이_아니면_404다() throws Exception {
		long viewer = data.user("민수");
		data.join(roomId, viewer, "VIEWER", "ACTIVE");

		for (long member : List.of(younghee, viewer)) {
			assertThat(invite(member).body.at("/data")).isEqualTo(json.readTree(
					"{\"code\": \"%s\", \"expired\": false, \"linkRole\": \"VIEWER\"}".formatted(code)));
		}
		invite(jisu).fails(404, "NOT_FOUND");
		send(get("/api/rooms/" + roomId + "/invite")).fails(401, "AUTH_REQUIRED");
	}

	@Test
	void 만료되거나_막힌_링크는_코드_없이_만료로_보인다() throws Exception {
		JsonNode expired = json.readTree("{\"code\": null, \"expired\": true, \"linkRole\": \"VIEWER\"}");

		given(clock.instant()).willReturn(EXPIRES);
		assertThat(invite(younghee).body.at("/data")).isEqualTo(expired);

		given(clock.instant()).willReturn(CREATED);
		revoke();
		assertThat(invite(younghee).body.at("/data")).isEqualTo(expired);
	}

	@Test
	void 새_링크가_생기면_새_링크가_보이고_전_링크로는_들어올_수_없다() throws Exception {
		revoke();
		String newCode = "new-" + code.substring(4);
		jdbc.update("INSERT INTO invites (room_id, code, expires_at, created_at) VALUES (?, ?, '2026-12-08', '2026-12-01')",
				roomId, newCode);

		assertThat(invite(younghee).body.at("/data/code").asString()).isEqualTo(newCode);
		join(jisu, code).fails(410, "INVITE_EXPIRED");
		assertThat(join(jisu, newCode).status).isEqualTo(200);
	}

	@Test
	void t19_쓸_수_있는_링크가_있으면_새로_만들_수_없다() throws Exception {
		given(clock.instant()).willReturn(EXPIRES.minusSeconds(1));

		createInvite(younghee).fails(409, "CONFLICT");

		assertThat(invite(younghee).body.at("/data/code").asString()).isEqualTo(code);
		assertThat(inviteCount()).isOne();
	}

	@Test
	void 만료되면_방장이_새_링크를_만들고_전_링크는_막히며_버전은_그대로다() throws Exception {
		given(clock.instant()).willReturn(EXPIRES);

		Result created = createInvite(younghee);

		String newCode = created.body.at("/data/code").asString();
		assertThat(newCode).isNotEqualTo(code);
		assertThat(created.body.at("/data")).isEqualTo(json.readTree(
				"{\"code\": \"%s\", \"expired\": false, \"linkRole\": \"VIEWER\"}".formatted(newCode)));
		assertThat(invite(younghee).body.at("/data")).isEqualTo(created.body.at("/data"));
		assertThat(version()).isOne();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM invites WHERE room_id = ? AND revoked_at IS NULL",
				Integer.class, roomId)).isOne();
		join(jisu, code).fails(410, "INVITE_EXPIRED");
		assertThat(join(jisu, newCode).status).isEqualTo(200);
	}

	@Test
	void 새_링크를_동시에_두_번_만들어도_하나만_생긴다() throws Exception {
		given(clock.instant()).willReturn(EXPIRES);

		List<Result> results = releaseTogether(() -> {
		}, () -> createInvite(younghee), () -> createInvite(younghee));

		assertThat(results).extracting(Result::status).containsExactlyInAnyOrder(200, 409);
		assertThat(inviteCount()).isEqualTo(2);
	}

	@Test
	void x04_방장이_아니면_새_링크를_만들_수_없다() throws Exception {
		given(clock.instant()).willReturn(EXPIRES);
		long editor = data.user("철수");
		long viewer = data.user("민수");
		data.join(roomId, editor, "EDITOR", "ACTIVE");
		data.join(roomId, viewer, "VIEWER", "ACTIVE");

		createInvite(editor).fails(403, "FORBIDDEN");
		createInvite(viewer).fails(403, "FORBIDDEN");
		createInvite(jisu).fails(404, "NOT_FOUND");
		send(post("/api/rooms/" + roomId + "/invite").with(csrfToken())).fails(401, "AUTH_REQUIRED");

		assertThat(inviteCount()).isOne();
	}

	@Test
	void t17_7일이_되기_1초_전에는_뷰어로_들어오고_버전이_오른다() throws Exception {
		Instant now = EXPIRES.minusSeconds(1);
		given(clock.instant()).willReturn(now);

		Result joined = join(jisu, code);

		assertThat(joined.status).isEqualTo(200);
		assertThat(joined.body.at("/data")).isEqualTo(json.readTree("{\"roomId\": %d}".formatted(roomId)));
		assertThat(role(jisu)).isEqualTo("VIEWER");
		assertThat(version()).isEqualTo(2);
		assertThat(send(get("/api/rooms/" + roomId + "/state"), jisu).status).isEqualTo(200);
	}

	@Test
	void t18_정확히_7일이면_410이고_들어오지_않는다() throws Exception {
		given(clock.instant()).willReturn(EXPIRES);

		join(jisu, code).fails(410, "INVITE_EXPIRED");
		preview(code, jisu).fails(410, "INVITE_EXPIRED");
		send(get("/api/invites/" + code)).fails(410, "INVITE_EXPIRED");

		assertThat(memberCount()).isOne();
		assertThat(version()).isOne();
	}

	@Test
	void t21_7명이면_들어오고_8명이면_409다() throws Exception {
		fillUpTo(7);

		assertThat(join(jisu, code).status).isEqualTo(200);
		join(data.user("아홉째"), code).fails(409, "ROOM_FULL");

		assertThat(memberCount()).isEqualTo(8);
		assertThat(version()).isEqualTo(2);
	}

	@Test
	void t21_나간_사람은_8명에_세지_않는다() throws Exception {
		fillUpTo(7);
		data.join(roomId, data.user("나간 이"), "EDITOR", "LEFT");
		data.join(roomId, data.user("내보낸 이"), "EDITOR", "REMOVED");

		assertThat(join(jisu, code).status).isEqualTo(200);
	}

	@Test
	void t22_7명일_때_두_사람이_동시에_들어오면_한_명만_들어온다() throws Exception {
		fillUpTo(7);

		List<Result> results = joinTogether(jisu, data.user("철수"));

		assertThat(results).extracting(Result::status).containsExactlyInAnyOrder(200, 409);
		results.stream().filter(result -> result.status == 409).forEach(result -> result.fails(409, "ROOM_FULL"));
		assertThat(memberCount()).isEqualTo(8);
		assertThat(version()).isEqualTo(2);
	}

	@Test
	void 같은_사람이_동시에_두_번_눌러도_한_번만_들어온다() throws Exception {
		assertThat(joinTogether(jisu, jisu)).extracting(Result::status).containsExactly(200, 200);

		assertThat(memberCount()).isEqualTo(2);
		assertThat(version()).isEqualTo(2);
	}

	@Test
	void 입장을_기다리는_동안_링크가_바뀌면_바뀐_대로_따른다() throws Exception {
		List<Result> joined = releaseTogether(
				() -> jdbc.update("UPDATE rooms SET link_role = 'EDITOR' WHERE id = ?", roomId), () -> join(jisu, code));
		assertThat(joined.getFirst().status).isEqualTo(200);
		assertThat(role(jisu)).isEqualTo("EDITOR");

		long late = data.user("철수");
		releaseTogether(this::revoke, () -> join(late, code)).getFirst().fails(410, "INVITE_EXPIRED");
		assertThat(memberCount()).isEqualTo(2);
	}

	@Test
	void 링크_권한을_바꾸려고_기다리는_동안_바뀐_이름과_버전을_덮어쓰지_않는다() throws Exception {
		Result changed = releaseTogether(
				() -> jdbc.update("UPDATE rooms SET name = '새 이름', version = 5 WHERE id = ?", roomId),
				() -> changeLinkRole(younghee, "{\"role\": \"EDITOR\"}")).getFirst();

		assertThat(changed.body.at("/data/version").asLong()).isEqualTo(6);
		assertThat(jdbc.queryForMap("SELECT name, link_role, version FROM rooms WHERE id = ?", roomId))
				.isEqualTo(Map.of("name", "새 이름", "link_role", "EDITOR", "version", 6L));
	}

	@Test
	void t23_이미_일행이면_인원과_권한이_그대로다() throws Exception {
		data.join(roomId, jisu, "EDITOR", "ACTIVE");
		fillUpTo(8);

		assertThat(join(jisu, code).body.at("/data/roomId").asLong()).isEqualTo(roomId);
		assertThat(join(younghee, code).status).isEqualTo(200);

		assertThat(memberCount()).isEqualTo(8);
		assertThat(role(jisu)).isEqualTo("EDITOR");
		assertThat(role(younghee)).isEqualTo("OWNER");
		assertThat(version()).isOne();
	}

	@Test
	void t24_링크_권한을_바꾸면_새로_들어온_사람만_편집자다() throws Exception {
		join(jisu, code);

		Result changed = changeLinkRole(younghee, "{\"role\": \"EDITOR\"}");
		assertThat(changed.status).isEqualTo(200);
		assertThat(changed.body.at("/data")).isEqualTo(json.readTree("{\"id\": %d, \"version\": 3}".formatted(roomId)));
		assertThat(invite(younghee).body.at("/data/linkRole").asString()).isEqualTo("EDITOR");

		long later = data.user("철수");
		join(later, code);
		assertThat(role(later)).isEqualTo("EDITOR");
		assertThat(role(jisu)).isEqualTo("VIEWER");
		Map<String, Object> room = jdbc.queryForMap("SELECT name, description FROM rooms WHERE id = ?", roomId);
		assertThat(room).containsEntry("name", "부산 2박").containsEntry("description", "비밀 여행");
	}

	@Test
	void 지금과_같은_링크_권한이면_버전이_그대로다() throws Exception {
		assertThat(changeLinkRole(younghee, "{\"role\": \"VIEWER\"}").body.at("/data/version").asLong()).isOne();
		assertThat(version()).isOne();
	}

	@Test
	void 방장이_아니면_링크_권한을_바꿀_수_없고_그대로다() throws Exception {
		long editor = data.user("철수");
		long viewer = data.user("민수");
		data.join(roomId, editor, "EDITOR", "ACTIVE");
		data.join(roomId, viewer, "VIEWER", "ACTIVE");

		changeLinkRole(editor, "{\"role\": \"EDITOR\"}").fails(403, "FORBIDDEN");
		changeLinkRole(viewer, "{\"role\": \"EDITOR\"}").fails(403, "FORBIDDEN");
		// 입력보다 권한을 먼저 확인한다
		changeLinkRole(viewer, "{\"role\": \"OWNER\"}").fails(403, "FORBIDDEN");
		changeLinkRole(jisu, "{\"role\": \"EDITOR\"}").fails(404, "NOT_FOUND");

		assertThat(linkRole()).isEqualTo("VIEWER");
		assertThat(version()).isOne();
	}

	@Test
	void 링크_권한은_편집자나_뷰어만_된다() throws Exception {
		for (String body : List.of("{}", "{\"role\": null}", "{\"role\": \"OWNER\"}", "{\"role\": \"editor\"}")) {
			Result result = changeLinkRole(younghee, body);
			result.fails(400, "INVALID_INPUT");
			assertThat(result.body.at("/error/fieldErrors/0/field").asString()).as(body).isEqualTo("role");
		}
		assertThat(linkRole()).isEqualTo("VIEWER");
	}

	@Test
	void t60_만료되거나_바뀐_링크여도_일행은_들어가고_일행이_아니면_410이다() throws Exception {
		data.join(roomId, jisu, "EDITOR", "ACTIVE");
		long stranger = data.user("철수");
		long left = data.user("나간 이");
		data.join(roomId, left, "EDITOR", "LEFT");

		given(clock.instant()).willReturn(EXPIRES);
		assertOnlyMembersPass(stranger, left);
		given(clock.instant()).willReturn(CREATED);
		revoke();
		assertOnlyMembersPass(stranger, left);

		assertThat(role(jisu)).isEqualTo("EDITOR");
		assertThat(memberCount()).isEqualTo(2);
		assertThat(version()).isOne();
	}

	@Test
	void 나갔거나_내보내진_사람이_다시_들어오면_있던_줄에_지금의_링크_권한을_받는다() throws Exception {
		Instant now = CREATED.plusSeconds(60);
		for (String status : List.of("LEFT", "REMOVED")) {
			long back = data.user("돌아온 이");
			data.join(roomId, back, "EDITOR", status);
			jdbc.update("UPDATE room_members SET ended_at = joined_at WHERE user_id = ?", back);
			Long id = jdbc.queryForObject("SELECT id FROM room_members WHERE user_id = ?", Long.class, back);
			given(clock.instant()).willReturn(now);

			assertThat(join(back, code).status).as(status).isEqualTo(200);

			Map<String, Object> row = jdbc.queryForMap("SELECT * FROM room_members WHERE user_id = ?", back);
			assertThat(row).as(status).containsEntry("id", id).containsEntry("status", "ACTIVE")
					.containsEntry("role", "VIEWER").containsEntry("ended_at", null)
					.containsEntry("joined_at", LocalDateTime.ofInstant(now, ZoneOffset.UTC));
		}
	}

	@Test
	void x11_로그인하지_않아도_회의실_이름만_보인다() throws Exception {
		Result preview = send(get("/api/invites/" + code));

		assertThat(preview.status).isEqualTo(200);
		assertThat(preview.body.at("/data")).isEqualTo(json.readTree("{\"roomName\": \"부산 2박\"}"));
	}

	@Test
	void 없는_코드는_404이고_대소문자를_구분한다() throws Exception {
		jdbc.update("UPDATE invites SET code = CONCAT('a', SUBSTRING(code, 2)) WHERE room_id = ?", roomId);
		String otherCase = "A" + code.substring(1);

		for (String unknown : List.of("none", otherCase, "a".repeat(300))) {
			send(get("/api/invites/" + unknown)).fails(404, "NOT_FOUND");
			join(jisu, unknown).fails(404, "NOT_FOUND");
		}
	}

	@Test
	void 입장과_권한_바꾸기는_로그인과_CSRF_토큰이_있어야_한다() throws Exception {
		send(post("/api/invites/" + code + "/join").with(csrfToken())).fails(401, "AUTH_REQUIRED");
		send(post("/api/invites/" + code + "/join"), jisu).fails(403, "FORBIDDEN");
		String linkRole = "/api/rooms/" + roomId + "/link-role";
		String body = "{\"role\": \"EDITOR\"}";
		send(patch(linkRole).with(csrfToken()).contentType(MediaType.APPLICATION_JSON).content(body))
				.fails(401, "AUTH_REQUIRED");
		send(patch(linkRole).contentType(MediaType.APPLICATION_JSON).content(body), younghee).fails(403, "FORBIDDEN");

		assertThat(memberCount()).isOne();
		assertThat(linkRole()).isEqualTo("VIEWER");
	}

	private void assertOnlyMembersPass(long... outsiders) throws Exception {
		assertThat(join(jisu, code).status).isEqualTo(200);
		assertThat(preview(code, jisu).body.at("/data/roomName").asString()).isEqualTo("부산 2박");
		for (long outsider : outsiders) {
			join(outsider, code).fails(410, "INVITE_EXPIRED");
			preview(code, outsider).fails(410, "INVITE_EXPIRED");
		}
	}

	private List<Result> joinTogether(long first, long second) throws Exception {
		return releaseTogether(() -> {
		}, () -> join(first, code), () -> join(second, code));
	}

	/** 회의실 줄을 잠가 요청이 모두 기다리게 하고, 그동안 change로 DB를 바꾼 뒤 함께 풀어 준다. */
	@SafeVarargs
	private List<Result> releaseTogether(Runnable change, Callable<Result>... requests) throws Exception {
		try (ExecutorService pool = Executors.newFixedThreadPool(requests.length)) {
			List<Future<Result>> waiting = transaction.execute(status -> {
				jdbc.queryForList("SELECT id FROM rooms WHERE id = ? FOR UPDATE", roomId);
				List<Future<Result>> submitted = Stream.of(requests).map(pool::submit).toList();
				sleep(1000);
				assertThat(submitted).noneMatch(Future::isDone);
				change.run();
				return submitted;
			});
			List<Result> results = new ArrayList<>();
			for (Future<Result> result : waiting) {
				results.add(result.get());
			}
			return results;
		}
	}

	private static void sleep(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}

	private void fillUpTo(int people) {
		for (int i = memberCount(); i < people; i++) {
			data.join(roomId, data.user("일행" + i), "VIEWER", "ACTIVE");
		}
	}

	private void revoke() {
		jdbc.update("UPDATE invites SET revoked_at = '2026-12-01' WHERE room_id = ?", roomId);
	}

	private int inviteCount() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM invites WHERE room_id = ?", Integer.class, roomId);
	}

	private int memberCount() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM room_members WHERE room_id = ? AND status = 'ACTIVE'",
				Integer.class, roomId);
	}

	private String role(long userId) {
		return jdbc.queryForObject("SELECT role FROM room_members WHERE room_id = ? AND user_id = ?", String.class, roomId,
				userId);
	}

	private String linkRole() {
		return jdbc.queryForObject("SELECT link_role FROM rooms WHERE id = ?", String.class, roomId);
	}

	private long version() {
		return jdbc.queryForObject("SELECT version FROM rooms WHERE id = ?", Long.class, roomId);
	}

	private Result invite(long userId) throws Exception {
		return send(get("/api/rooms/" + roomId + "/invite"), userId);
	}

	private Result createInvite(long userId) throws Exception {
		return send(post("/api/rooms/" + roomId + "/invite").with(csrfToken()), userId);
	}

	private Result preview(String code, long userId) throws Exception {
		return send(get("/api/invites/" + code), userId);
	}

	private Result join(long userId, String code) throws Exception {
		return send(post("/api/invites/" + code + "/join").with(csrfToken()), userId);
	}

	private Result changeLinkRole(long userId, String body) throws Exception {
		return send(patch("/api/rooms/" + roomId + "/link-role").with(csrfToken())
				.contentType(MediaType.APPLICATION_JSON).content(body), userId);
	}

	private Result send(MockHttpServletRequestBuilder request, long userId) throws Exception {
		return send(request.with(loggedIn(userId)));
	}

	private Result send(MockHttpServletRequestBuilder request) throws Exception {
		MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
		return new Result(response.getStatus(), json.readTree(response.getContentAsString(StandardCharsets.UTF_8)));
	}

	/** Spring의 csrf()를 쓰지 않는 이유는 RoomApiTest에 있다. */
	private static RequestPostProcessor csrfToken() {
		return request -> {
			request.setCookies(new Cookie("XSRF-TOKEN", "test-token"));
			request.addHeader("X-XSRF-TOKEN", "test-token");
			return request;
		};
	}

	private static RequestPostProcessor loggedIn(long userId) {
		return authentication(UsernamePasswordAuthenticationToken.authenticated(userId, null, List.of()));
	}

	private record Result(int status, JsonNode body) {

		void fails(int status, String code) {
			assertThat(this.status).isEqualTo(status);
			assertThat(body.at("/error/code").asString()).isEqualTo(code);
		}
	}
}
