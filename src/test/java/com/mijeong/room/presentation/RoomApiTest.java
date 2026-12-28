package com.mijeong.room.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.mijeong.RoomTestData;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
class RoomApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	JsonMapper json;

	private RoomTestData data;
	private long younghee;
	private long jisu;

	@BeforeEach
	void 이용자를_만든다() {
		data = new RoomTestData(jdbc);
		younghee = data.user("영희");
		jisu = data.user("지수");
	}

	@AfterEach
	void 만든_것을_지운다() {
		data.clear();
	}

	@Test
	void t07_이름만_적어도_방장과_기본_폴더와_태그_5개와_초대_링크가_함께_생긴다() throws Exception {
		Result created = create(younghee, "{\"name\": \" 부산 2박 \"}");
		assertThat(created.status).isEqualTo(200);
		assertThat(created.body.at("/data/version").asLong()).isOne();
		long roomId = created.body.at("/data/id").asLong();

		JsonNode state = state(younghee, roomId, "").body.at("/data");
		assertThat(state.at("/changed").asBoolean()).isTrue();
		assertThat(state.at("/version").asLong()).isOne();
		assertThat(state.at("/room")).isEqualTo(json.readTree("""
				{"id": %d, "name": "부산 2박", "description": null, "country": "KR", "startDate": null, "endDate": null,
				 "linkRole": "VIEWER"}""".formatted(roomId)));
		assertThat(state.at("/members").size()).isOne();
		assertThat(state.at("/members/0/id").asLong()).isEqualTo(state.at("/myMemberId").asLong());
		assertThat(state.at("/members/0/nickname").asString()).isEqualTo("영희");
		assertThat(state.at("/members/0/role").asString()).isEqualTo("OWNER");
		assertThat(state.at("/members/0/status").asString()).isEqualTo("ACTIVE");
		assertThat(state.at("/folders").size()).isOne();
		assertThat(state.at("/folders/0/name").asString()).isEqualTo("기본");
		assertThat(state.at("/folders/0/isDefault").asBoolean()).isTrue();
		assertThat(state.at("/tags").valueStream().map(tag -> tag.at("/name").asString() + tag.at("/code").asString()))
				.containsExactly("명소SIGHT", "음식점FOOD", "카페CAFE", "쇼핑SHOP", "기타ETC");
		for (String notYet : List.of("onlineMemberIds", "editRequests", "places", "planItems")) {
			assertThat(state.at("/" + notYet).isArray()).as(notYet).isTrue();
			assertThat(state.at("/" + notYet).size()).as(notYet).isZero();
		}

		Map<String, Object> invite = jdbc.queryForMap("SELECT code, expires_at, revoked_at FROM invites WHERE room_id = ?",
				roomId);
		assertThat((String) invite.get("code")).matches("[A-Za-z0-9_-]{32}");
		assertThat(((LocalDateTime) invite.get("expires_at")).toInstant(ZoneOffset.UTC))
				.isBetween(Instant.now().plus(Duration.ofDays(7)).minusSeconds(60), Instant.now().plus(Duration.ofDays(7)));
		assertThat(invite.get("revoked_at")).isNull();
	}

	@Test
	void t10_기간과_설명이_적은_그대로_저장된다() throws Exception {
		long roomId = create(younghee, """
				{"name": "부산", "description": "바다", "startDate": "2027-02-06", "endDate": "2027-03-07"}""")
				.body.at("/data/id").asLong();

		JsonNode room = state(younghee, roomId, "").body.at("/data/room");
		assertThat(room.at("/description").asString()).isEqualTo("바다");
		assertThat(room.at("/startDate").asString()).isEqualTo("2027-02-06");
		assertThat(room.at("/endDate").asString()).isEqualTo("2027-03-07");
		assertThat(jdbc.queryForObject("SELECT CAST(start_date AS CHAR) FROM rooms WHERE id = ?", String.class, roomId))
				.isEqualTo("2027-02-06");
	}

	@Test
	void t08_t09_t11_t12_t13_규칙에_어긋나면_400이고_아무것도_생기지_않는다() throws Exception {
		for (String body : List.of("{}", "{\"name\": \"\"}", "{\"name\": \"" + "가".repeat(31) + "\"}",
				"{\"name\": \"부산\", \"startDate\": \"2027-02-06\", \"endDate\": \"2027-03-08\"}",
				"{\"name\": \"부산\", \"startDate\": \"2027-02-06\", \"endDate\": \"2027-02-05\"}",
				"{\"name\": \"부산\", \"startDate\": \"2027-02-06\"}",
				"{\"name\": \"부산\", \"startDate\": \"2027-02-30\", \"endDate\": \"2027-03-01\"}")) {
			create(younghee, body).fails(400, "INVALID_INPUT");
		}
		assertThat(send(get("/api/rooms"), younghee).body.at("/data/items").size()).isZero();
	}

	@Test
	void x01_일행이_아니거나_나갔거나_없는_회의실은_모두_404다() throws Exception {
		long roomId = create(younghee, "{\"name\": \"부산\"}").body.at("/data/id").asLong();
		long left = data.user("철수");
		data.join(roomId, left, "EDITOR", "LEFT");

		state(jisu, roomId, "").fails(404, "NOT_FOUND");
		state(jisu, roomId, "?since=1").fails(404, "NOT_FOUND");
		state(left, roomId, "").fails(404, "NOT_FOUND");
		state(younghee, Long.MAX_VALUE, "").fails(404, "NOT_FOUND");
	}

	@Test
	void x02_내_회의실만_최근에_바뀐_순서로_나온다() throws Exception {
		long old = create(younghee, "{\"name\": \"먼저\"}").body.at("/data/id").asLong();
		long recent = create(younghee, "{\"name\": \"나중\"}").body.at("/data/id").asLong();
		long left = create(younghee, "{\"name\": \"지수가 나간 곳\"}").body.at("/data/id").asLong();
		data.join(old, jisu, "VIEWER", "ACTIVE");
		data.join(left, jisu, "VIEWER", "LEFT");
		jdbc.update("UPDATE rooms SET updated_at = '2026-01-01 00:00:00' WHERE id = ?", left);
		jdbc.update("UPDATE rooms SET updated_at = '2030-01-01 00:00:00' WHERE id = ?", old);

		JsonNode mine = send(get("/api/rooms"), younghee).body.at("/data/items");
		assertThat(mine.valueStream().map(room -> room.at("/id").asLong())).containsExactly(old, recent, left);
		assertThat(mine.at("/0")).isEqualTo(json.readTree("""
				{"id": %d, "name": "먼저", "startDate": null, "endDate": null, "myRole": "OWNER",
				 "updatedAt": "2030-01-01T00:00:00Z"}""".formatted(old)));

		JsonNode jisus = send(get("/api/rooms"), jisu).body.at("/data/items");
		assertThat(jisus.valueStream().map(room -> room.at("/id").asLong())).containsExactly(old);
		assertThat(jisus.at("/0/myRole").asString()).isEqualTo("VIEWER");
	}

	@Test
	void x05_로그인하지_않으면_401이고_저장되지_않는다() throws Exception {
		int before = roomCount();
		send(post("/api/rooms").with(csrfToken()).contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"부산\"}"))
				.fails(401, "AUTH_REQUIRED");
		send(get("/api/rooms")).fails(401, "AUTH_REQUIRED");
		send(get("/api/rooms/1/state")).fails(401, "AUTH_REQUIRED");
		assertThat(roomCount()).isEqualTo(before);
	}

	@Test
	void x06_CSRF_토큰이_없으면_403이고_저장되지_않는다() throws Exception {
		send(post("/api/rooms").contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"부산\"}"), younghee)
				.fails(403, "FORBIDDEN");
		assertThat(send(get("/api/rooms"), younghee).body.at("/data/items").size()).isZero();
	}

	@Test
	void x12_본문에_다른_이용자_번호를_넣어도_방장은_나다() throws Exception {
		create(younghee, "{\"name\": \"부산\", \"userId\": %d}".formatted(jisu));

		assertThat(send(get("/api/rooms"), younghee).body.at("/data/items/0/myRole").asString()).isEqualTo("OWNER");
		assertThat(send(get("/api/rooms"), jisu).body.at("/data/items").size()).isZero();
	}

	@Test
	void t43_지금_버전을_보내면_바뀐_것이_없고_다른_버전이면_전체를_준다() throws Exception {
		long roomId = create(younghee, "{\"name\": \"부산\"}").body.at("/data/id").asLong();

		assertThat(state(younghee, roomId, "?since=1").body.at("/data")).isEqualTo(json.readTree("""
				{"changed": false, "version": 1, "onlineMemberIds": [], "myMemberId": null, "room": null,
				 "members": null, "editRequests": null, "folders": null, "tags": null, "places": null,
				 "planItems": null}"""));
		for (String since : List.of("?since=0", "?since=2")) {
			assertThat(state(younghee, roomId, since).body.at("/data/changed").asBoolean()).as(since).isTrue();
		}
		state(younghee, roomId, "?since=abc").fails(400, "INVALID_INPUT");
	}

	@Test
	void 일행에는_참여_중인_사람만_닉네임과_함께_나온다() throws Exception {
		long roomId = create(younghee, "{\"name\": \"부산\"}").body.at("/data/id").asLong();
		data.join(roomId, jisu, "VIEWER", "ACTIVE");
		data.join(roomId, data.user("철수"), "EDITOR", "REMOVED");

		JsonNode state = state(jisu, roomId, "").body.at("/data");
		assertThat(state.at("/members").valueStream().map(m -> m.at("/nickname").asString() + m.at("/role").asString()))
				.containsExactly("영희OWNER", "지수VIEWER");
		assertThat(state.at("/myMemberId").asLong()).isEqualTo(state.at("/members/1/id").asLong());
	}

	private int roomCount() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM rooms", Integer.class);
	}

	private Result create(long userId, String body) throws Exception {
		return send(post("/api/rooms").with(csrfToken()).contentType(MediaType.APPLICATION_JSON).content(body), userId);
	}

	private Result state(long userId, long roomId, String query) throws Exception {
		return send(get("/api/rooms/" + roomId + "/state" + query), userId);
	}

	private Result send(MockHttpServletRequestBuilder request, long userId) throws Exception {
		return send(request.with(loggedIn(userId)));
	}

	private Result send(MockHttpServletRequestBuilder request) throws Exception {
		MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
		return new Result(response.getStatus(), json.readTree(response.getContentAsString(StandardCharsets.UTF_8)));
	}

	/** 화면처럼 쿠키와 헤더에 같은 값을 넣는다. Spring의 csrf()는 다른 테스트와 함께 쓰는 서버의 CSRF 설정을 바꿔 놓아 쓰지 않는다. */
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
