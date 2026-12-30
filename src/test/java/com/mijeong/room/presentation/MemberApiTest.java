package com.mijeong.room.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.mijeong.RoomTestData;
import com.mijeong.TestApi;
import com.mijeong.TestApi.Result;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 방장 영희, 편집자 철수, 뷰어 민수와 수진이 있는 회의실. 지수는 일행이 아니다. */
@SpringBootTest
@AutoConfigureMockMvc
class MemberApiTest {

	private static final String ALLOW = "{\"approve\": true}";
	private static final String REJECT = "{\"approve\": false}";
	private static final String EDITOR = "{\"role\": \"EDITOR\"}";
	private static final String VIEWER = "{\"role\": \"VIEWER\"}";

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	JsonMapper json;
	@Autowired
	TransactionTemplate transaction;

	private TestApi api;
	private RoomTestData data;
	private long younghee;
	private long cheolsu;
	private long minsu;
	private long sujin;
	private long jisu;
	private long roomId;

	@BeforeEach
	void 회의실을_만든다() throws Exception {
		api = new TestApi(mvc, json);
		data = new RoomTestData(jdbc);
		younghee = data.user("영희");
		cheolsu = data.user("철수");
		minsu = data.user("민수");
		sujin = data.user("수진");
		jisu = data.user("지수");
		roomId = createRoom(younghee);
		data.join(roomId, cheolsu, "EDITOR", "ACTIVE");
		data.join(roomId, minsu, "VIEWER", "ACTIVE");
		data.join(roomId, sujin, "VIEWER", "ACTIVE");
	}

	@AfterEach
	void 만든_것을_지운다() {
		data.clear();
	}

	@Test
	void 뷰어가_요청하고_방장이_허용하면_편집자가_되고_버전이_오른다() throws Exception {
		Result requested = request(minsu);
		long requestId = requested.data("/id").asLong();
		assertThat(requested.data("/version").asLong()).isEqualTo(2);
		assertThat(role(minsu)).isEqualTo("VIEWER");

		Result allowed = decide(younghee, requestId, ALLOW);

		assertThat(allowed.data("")).isEqualTo(json.readTree("{\"id\": %d, \"version\": 3}".formatted(requestId)));
		assertThat(version()).isEqualTo(3);
		assertThat(role(minsu)).isEqualTo("EDITOR");
		assertThat(statuses(minsu)).containsExactly("APPROVED");
		assertThat(decidedCount()).isOne();
		assertThat(editRequests(younghee)).isEmpty();
	}

	@Test
	void t25_기다리는_중에_또_요청하면_409이고_거절된_뒤에는_다시_요청할_수_있다() throws Exception {
		long requestId = request(minsu).data("/id").asLong();

		request(minsu).fails(409, "CONFLICT");
		assertThat(version()).isEqualTo(2);

		assertThat(decide(younghee, requestId, REJECT).data("/version").asLong()).isEqualTo(3);
		assertThat(role(minsu)).isEqualTo("VIEWER");
		assertThat(decidedCount()).isOne();
		assertThat(request(minsu).data("/id").asLong()).isNotEqualTo(requestId);
		assertThat(statuses(minsu)).containsExactly("REJECTED", "PENDING");
	}

	@Test
	void t62_기다리는_뷰어를_방장이_바로_편집자로_바꾸면_요청도_허용으로_끝난다() throws Exception {
		long requestId = request(minsu).data("/id").asLong();
		request(sujin).data("/id");

		Result changed = changeRole(younghee, minsu, EDITOR);

		assertThat(changed.data("/id").asLong()).isEqualTo(memberId(minsu));
		assertThat(changed.data("/version").asLong()).isEqualTo(4);
		assertThat(version()).isEqualTo(4);
		assertThat(role(minsu)).isEqualTo("EDITOR");
		assertThat(statuses(minsu)).containsExactly("APPROVED");
		assertThat(statuses(sujin)).containsExactly("PENDING");
		assertThat(editRequests(younghee)).hasSize(1);
		decide(younghee, requestId, REJECT).fails(409, "CONFLICT");
		assertThat(role(minsu)).isEqualTo("EDITOR");
	}

	@Test
	void x10_기다리는_요청은_방장에게만_보인다() throws Exception {
		long requestId = request(minsu).data("/id").asLong();

		List<JsonNode> seen = editRequests(younghee);

		assertThat(seen).hasSize(1);
		assertThat(seen.getFirst().propertyNames()).containsExactlyInAnyOrder("id", "memberId", "createdAt");
		assertThat(seen.getFirst().at("/id").asLong()).isEqualTo(requestId);
		assertThat(seen.getFirst().at("/memberId").asLong()).isEqualTo(memberId(minsu));
		assertThat(Instant.parse(seen.getFirst().at("/createdAt").asString()))
				.isCloseTo(Instant.now(), within(1, ChronoUnit.MINUTES));
		assertThat(editRequests(cheolsu)).isEmpty();
		assertThat(editRequests(minsu)).isEmpty();
	}

	@Test
	void 요청한_뷰어에게만_기다리는_중이라고_보이고_다시_읽어도_같다() throws Exception {
		assertThat(myEditRequest(minsu).isNull()).isTrue();

		long requestId = request(minsu).data("/id").asLong();

		for (int read = 0; read < 2; read++) {
			assertThat(myEditRequest(minsu)).isEqualTo(myEditRequestOf(requestId, "PENDING"));
		}
		for (long other : List.of(younghee, cheolsu, sujin)) {
			assertThat(myEditRequest(other).isNull()).isTrue();
		}
		assertThat(editRequests(minsu)).isEmpty();
	}

	@Test
	void 거절되면_REJECTED가_오고_다시_요청하면_PENDING으로_바뀐다() throws Exception {
		long requestId = request(minsu).data("/id").asLong();
		long sujinRequest = request(sujin).data("/id").asLong();

		long rejected = decide(younghee, requestId, REJECT).data("/version").asLong();

		// 거절 전 버전을 가진 화면이 새 상태를 받는다
		assertThat(api.get(minsu, "/api/rooms/" + roomId + "/state?since=" + (rejected - 1)).data("/myEditRequest"))
				.isEqualTo(myEditRequestOf(requestId, "REJECTED"));
		assertThat(api.get(minsu, "/api/rooms/" + roomId + "/state?since=" + rejected).data("/myEditRequest").isNull())
				.isTrue();
		assertThat(myEditRequest(sujin)).isEqualTo(myEditRequestOf(sujinRequest, "PENDING"));

		long again = request(minsu).data("/id").asLong();

		assertThat(myEditRequest(minsu)).isEqualTo(myEditRequestOf(again, "PENDING"));
	}

	@Test
	void 허용되었거나_취소된_요청은_보이지_않고_편집자에게는_거절된_요청도_보이지_않는다() throws Exception {
		long requestId = request(minsu).data("/id").asLong();
		decide(younghee, requestId, ALLOW).data("/version");
		assertThat(myEditRequest(minsu).isNull()).isTrue();
		// 허용으로 편집자가 된 뒤 다시 뷰어가 되어도 끝난 요청이다
		changeRole(younghee, minsu, VIEWER).data("/version");
		assertThat(myEditRequest(minsu).isNull()).isTrue();

		decide(younghee, request(sujin).data("/id").asLong(), REJECT).data("/version");
		changeRole(younghee, sujin, EDITOR).data("/version");
		assertThat(myEditRequest(sujin).isNull()).isTrue();

		request(minsu).data("/id");
		String code = inviteCode();
		leave(minsu).data("");
		join(minsu, code).data("");
		assertThat(myEditRequest(minsu).isNull()).isTrue();
	}

	@Test
	void 여러_명이_동시에_요청하면_모두_먼저_온_순서로_보이고_따로_답할_수_있다() throws Exception {
		List<Result> results = releaseTogether(() -> request(minsu), () -> request(sujin));

		assertThat(results).extracting(Result::status).containsOnly(200);
		assertThat(version()).isEqualTo(3);
		List<JsonNode> seen = editRequests(younghee);
		assertThat(seen).extracting(request -> request.at("/memberId").asLong())
				.containsExactlyInAnyOrder(memberId(minsu), memberId(sujin));
		assertThat(seen).extracting(request -> request.at("/id").asLong()).isSorted();

		decide(younghee, results.getFirst().data("/id").asLong(), ALLOW).data("/version");
		decide(younghee, results.getLast().data("/id").asLong(), REJECT).data("/version");
		assertThat(role(minsu)).isEqualTo("EDITOR");
		assertThat(role(sujin)).isEqualTo("VIEWER");
	}

	@Test
	void 같은_사람이_동시에_두_번_요청해도_하나만_생긴다() throws Exception {
		List<Result> results = releaseTogether(() -> request(minsu), () -> request(minsu));

		assertThat(results).extracting(Result::status).containsExactlyInAnyOrder(200, 409);
		assertThat(statuses(minsu)).containsExactly("PENDING");
		assertThat(version()).isEqualTo(2);
	}

	@Test
	void 허용과_거절을_동시에_눌러도_하나만_된다() throws Exception {
		long requestId = request(minsu).data("/id").asLong();

		List<Result> results = releaseTogether(() -> decide(younghee, requestId, ALLOW),
				() -> decide(younghee, requestId, REJECT));

		assertThat(results).extracting(Result::status).containsExactlyInAnyOrder(200, 409);
		boolean allowed = results.getFirst().status() == 200;
		assertThat(statuses(minsu)).containsExactly(allowed ? "APPROVED" : "REJECTED");
		assertThat(role(minsu)).isEqualTo(allowed ? "EDITOR" : "VIEWER");
		assertThat(version()).isEqualTo(3);
	}

	@Test
	void 요청은_뷰어만_할_수_있다() throws Exception {
		request(younghee).fails(403, "FORBIDDEN");
		request(cheolsu).fails(403, "FORBIDDEN");
		request(jisu).fails(404, "NOT_FOUND");
		assertThat(version()).isOne();
	}

	@Test
	void 방장이_아니면_답하거나_권한을_바꿀_수_없다() throws Exception {
		long requestId = request(minsu).data("/id").asLong();

		for (long member : List.of(cheolsu, minsu)) {
			decide(member, requestId, ALLOW).fails(403, "FORBIDDEN");
			changeRole(member, minsu, EDITOR).fails(403, "FORBIDDEN");
			// 입력보다 권한을 먼저 확인한다
			decide(member, requestId, "{}").fails(403, "FORBIDDEN");
			changeRole(member, minsu, "{}").fails(403, "FORBIDDEN");
		}
		decide(jisu, requestId, ALLOW).fails(404, "NOT_FOUND");
		changeRole(jisu, minsu, EDITOR).fails(404, "NOT_FOUND");

		assertThat(role(minsu)).isEqualTo("VIEWER");
		assertThat(statuses(minsu)).containsExactly("PENDING");
		assertThat(version()).isEqualTo(2);
	}

	@Test
	void 방장은_요청이_없어도_권한을_바꾸고_뷰어가_된_사람은_바로_고칠_수_없다() throws Exception {
		assertThat(changeRole(younghee, minsu, EDITOR).data("/version").asLong()).isEqualTo(2);
		assertThat(role(minsu)).isEqualTo("EDITOR");
		assertThat(changeRole(younghee, cheolsu, VIEWER).data("/version").asLong()).isEqualTo(3);
		assertThat(role(cheolsu)).isEqualTo("VIEWER");

		api.post(cheolsu, "/api/rooms/" + roomId + "/folders", "{\"name\": \"맛집\"}").fails(403, "FORBIDDEN");
	}

	@Test
	void 방장_자신의_권한은_409이고_그대로다() throws Exception {
		changeRole(younghee, younghee, EDITOR).fails(409, "CONFLICT");
		changeRole(younghee, younghee, VIEWER).fails(409, "CONFLICT");

		assertThat(role(younghee)).isEqualTo("OWNER");
		assertThat(version()).isOne();
	}

	@Test
	void 지금과_같은_권한이면_버전이_그대로다() throws Exception {
		assertThat(changeRole(younghee, cheolsu, EDITOR).data("/version").asLong()).isOne();
		assertThat(changeRole(younghee, minsu, VIEWER).data("/version").asLong()).isOne();
		assertThat(version()).isOne();
	}

	@Test
	void 값이_없거나_틀리면_400이다() throws Exception {
		long requestId = request(minsu).data("/id").asLong();

		for (String body : List.of("{}", "{\"approve\": null}")) {
			Result result = decide(younghee, requestId, body);
			result.fails(400, "INVALID_INPUT");
			assertThat(result.body().at("/error/fieldErrors/0/field").asString()).isEqualTo("approve");
		}
		for (String body : List.of("{}", "{\"role\": null}", "{\"role\": \"OWNER\"}", "{\"role\": \"editor\"}")) {
			Result result = changeRole(younghee, minsu, body);
			result.fails(400, "INVALID_INPUT");
			assertThat(result.body().at("/error/fieldErrors/0/field").asString()).as(body).isEqualTo("role");
		}
		assertThat(role(minsu)).isEqualTo("VIEWER");
		assertThat(version()).isEqualTo(2);
	}

	@Test
	void 다른_회의실의_요청과_일행이나_나간_사람은_404다() throws Exception {
		long otherRoom = createRoom(jisu);
		data.join(otherRoom, minsu, "VIEWER", "ACTIVE");
		long otherRequest = api.post(minsu, "/api/rooms/" + otherRoom + "/edit-requests", "").data("/id").asLong();
		long otherMember = jdbc.queryForObject("SELECT id FROM room_members WHERE room_id = ? AND user_id = ?", Long.class,
				otherRoom, minsu);
		long left = data.user("나간 사람");
		data.join(roomId, left, "VIEWER", "LEFT");

		decide(younghee, otherRequest, ALLOW).fails(404, "NOT_FOUND");
		changeRoleOf(younghee, otherMember, EDITOR).fails(404, "NOT_FOUND");
		changeRole(younghee, left, EDITOR).fails(404, "NOT_FOUND");

		assertThat(jdbc.queryForObject("SELECT role FROM room_members WHERE id = ?", String.class, otherMember))
				.isEqualTo("VIEWER");
		assertThat(role(left)).isEqualTo("VIEWER");
		assertThat(version()).isOne();
	}

	@Test
	void t20_내보내면_바로_볼_수_없고_전_링크로_다시_들어올_수_없다() throws Exception {
		String oldCode = inviteCode();

		Result removed = remove(younghee, minsu);

		assertThat(removed.data("")).isEqualTo(
				json.readTree("{\"id\": %d, \"version\": 2}".formatted(memberId(minsu))));
		assertThat(version()).isEqualTo(2);
		assertThat(jdbc.queryForMap("SELECT status, ended_at IS NOT NULL AS ended FROM room_members WHERE id = ?",
				memberId(minsu))).containsEntry("status", "REMOVED").containsEntry("ended", 1L);
		api.get(minsu, "/api/rooms/" + roomId + "/state").fails(404, "NOT_FOUND");
		assertThat(api.get(minsu, "/api/rooms").data("/items")).isEmpty();
		assertThat(api.get(younghee, "/api/rooms/" + roomId + "/state").data("/members")).hasSize(3);

		String newCode = inviteCode();
		assertThat(newCode).isNotEqualTo(oldCode);
		join(minsu, oldCode).fails(410, "INVITE_EXPIRED");
		join(jisu, oldCode).fails(410, "INVITE_EXPIRED");
		// 계정을 막는 것은 아니라서 새 링크를 받으면 들어온다
		join(minsu, newCode).data("/roomId");
		assertThat(role(minsu)).isEqualTo("VIEWER");
	}

	@Test
	void x07_내보낸_사람은_열어_둔_화면에서_고칠_수_없고_담은_일정과_닉네임은_남는다() throws Exception {
		long placeId = addPlace(cheolsu);
		long itemId = api.post(cheolsu, "/api/rooms/" + roomId + "/plan-items", "{\"placeId\": %d}".formatted(placeId))
				.data("/id").asLong();

		remove(younghee, cheolsu).data("");

		api.patch(cheolsu, "/api/rooms/" + roomId + "/plan-items/" + itemId, "{\"memo\": \"몰래\"}")
				.fails(404, "NOT_FOUND");
		JsonNode state = api.get(younghee, "/api/rooms/" + roomId + "/state").data("");
		assertThat(state.at("/places/0/createdByNickname").asString()).isEqualTo("철수");
		assertThat(state.at("/planItems/0/createdByNickname").asString()).isEqualTo("철수");
		assertThat(state.at("/planItems/0/memo").isNull()).isTrue();
	}

	@Test
	void 내보낸_사람이_기다리던_요청은_취소되고_다시_들어와_요청할_수_있다() throws Exception {
		long requestId = request(minsu).data("/id").asLong();
		request(sujin).data("");

		remove(younghee, minsu).data("");

		assertThat(statuses(minsu)).containsExactly("CANCELED");
		assertThat(decidedCount()).isOne();
		assertThat(statuses(sujin)).containsExactly("PENDING");
		assertThat(editRequests(younghee)).hasSize(1);
		decide(younghee, requestId, ALLOW).fails(409, "CONFLICT");

		join(minsu, inviteCode()).data("");
		request(minsu).data("");
		assertThat(statuses(minsu)).containsExactly("CANCELED", "PENDING");
	}

	@Test
	void 방장_자신을_내보내면_409이고_링크도_그대로다() throws Exception {
		String code = inviteCode();

		remove(younghee, younghee).fails(409, "CONFLICT");

		assertThat(inviteCode()).isEqualTo(code);
		assertThat(version()).isOne();
	}

	@Test
	void x04_방장이_아니면_내보낼_수_없고_없는_일행은_404다() throws Exception {
		String code = inviteCode();
		long jisuRoom = createRoom(jisu);
		long jisuMember = jdbc.queryForObject("SELECT id FROM room_members WHERE room_id = ?", Long.class, jisuRoom);

		remove(cheolsu, minsu).fails(403, "FORBIDDEN");
		remove(minsu, minsu).fails(403, "FORBIDDEN");
		remove(jisu, minsu).fails(404, "NOT_FOUND");
		api.delete(younghee, "/api/rooms/" + roomId + "/members/" + jisuMember).fails(404, "NOT_FOUND");
		assertThat(inviteCode()).isEqualTo(code);
		assertThat(version()).isOne();
		assertThat(api.get(younghee, "/api/rooms/" + roomId + "/state").data("/members")).hasSize(4);
	}

	@Test
	void 동시에_두_번_내보내도_링크는_한_번만_바뀐다() throws Exception {
		List<Result> results = releaseTogether(() -> remove(younghee, minsu), () -> remove(younghee, minsu));

		assertThat(results).extracting(Result::status).containsExactlyInAnyOrder(200, 404);
		assertThat(version()).isEqualTo(2);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM invites WHERE room_id = ?", Integer.class, roomId))
				.isEqualTo(2);
	}

	@Test
	void t26_t70_편집자가_나가면_일행에서_빠지고_담은_일정과_닉네임은_남는다() throws Exception {
		long placeId = addPlace(cheolsu);
		api.post(cheolsu, "/api/rooms/" + roomId + "/plan-items", "{\"placeId\": %d}".formatted(placeId)).data("");
		String code = inviteCode();
		JsonNode before = api.get(younghee, "/api/rooms/" + roomId + "/state").data("");

		assertThat(leave(cheolsu).data("").isNull()).isTrue();

		assertThat(jdbc.queryForMap("SELECT status, ended_at IS NOT NULL AS ended FROM room_members WHERE id = ?",
				memberId(cheolsu))).containsEntry("status", "LEFT").containsEntry("ended", 1L);
		JsonNode after = api.get(younghee, "/api/rooms/" + roomId + "/state").data("");
		assertThat(after.at("/version").asLong()).isEqualTo(before.at("/version").asLong() + 1);
		assertThat(after.at("/members").valueStream().map(member -> member.at("/id").asLong()))
				.containsExactly(memberId(younghee), memberId(minsu), memberId(sujin));
		assertThat(after.at("/places")).isEqualTo(before.at("/places"));
		assertThat(after.at("/planItems")).isEqualTo(before.at("/planItems"));
		assertThat(after.at("/places/0/createdByNickname").asString()).isEqualTo("철수");
		assertThat(after.at("/planItems/0/createdByNickname").asString()).isEqualTo("철수");
		assertThat(inviteCode()).isEqualTo(code);

		assertThat(api.get(cheolsu, "/api/rooms").data("/items")).isEmpty();
		api.get(cheolsu, "/api/rooms/" + roomId + "/state").fails(404, "NOT_FOUND");
		leave(cheolsu).fails(404, "NOT_FOUND");
	}

	@Test
	void t27_방장이_나가려_하면_409와_안내가_오고_아무것도_안_바뀐다() throws Exception {
		Result result = leave(younghee);

		result.fails(409, "CONFLICT");
		assertThat(result.body().at("/error/message").asString()).isEqualTo("방장은 나갈 수 없습니다. 회의실 삭제만 할 수 있습니다.");
		assertThat(version()).isOne();
		assertThat(api.get(younghee, "/api/rooms/" + roomId + "/state").data("/members")).hasSize(4);
	}

	@Test
	void t61_기다리던_뷰어가_나갔다가_다시_들어와_요청하면_방장에게_새_요청_하나만_보인다() throws Exception {
		long oldRequest = request(minsu).data("/id").asLong();
		String code = inviteCode();

		leave(minsu).data("");

		assertThat(statuses(minsu)).containsExactly("CANCELED");
		assertThat(decidedCount()).isOne();
		assertThat(editRequests(younghee)).isEmpty();
		decide(younghee, oldRequest, ALLOW).fails(409, "CONFLICT");

		join(minsu, code).data("");
		long newRequest = request(minsu).data("/id").asLong();
		assertThat(statuses(minsu)).containsExactly("CANCELED", "PENDING");
		assertThat(editRequests(younghee)).extracting(each -> each.at("/id").asLong()).containsExactly(newRequest);
	}

	@Test
	void 일행이_아니면_나갈_수_없고_404다() throws Exception {
		leave(jisu).fails(404, "NOT_FOUND");

		assertThat(version()).isOne();
	}

	@Test
	void 동시에_두_번_나가거나_나가는_순간_내보내도_한_번만_처리된다() throws Exception {
		assertThat(releaseTogether(() -> leave(minsu), () -> leave(minsu))).extracting(Result::status)
				.containsExactlyInAnyOrder(200, 404);
		assertThat(version()).isEqualTo(2);

		assertThat(releaseTogether(() -> leave(sujin), () -> remove(younghee, sujin))).extracting(Result::status)
				.containsExactlyInAnyOrder(200, 404);
		assertThat(version()).isEqualTo(3);
	}

	@Test
	void 로그인하지_않으면_401이다() throws Exception {
		String room = "/api/rooms/" + roomId;
		api.send(TestApi.withBody(MockMvcRequestBuilders.post(room + "/edit-requests"), "")).fails(401, "AUTH_REQUIRED");
		api.send(TestApi.withBody(MockMvcRequestBuilders.patch(room + "/edit-requests/1"), ALLOW))
				.fails(401, "AUTH_REQUIRED");
		api.send(TestApi.withBody(MockMvcRequestBuilders.patch(room + "/members/1"), EDITOR))
				.fails(401, "AUTH_REQUIRED");
		api.send(TestApi.withBody(MockMvcRequestBuilders.delete(room + "/members/1"), "")).fails(401, "AUTH_REQUIRED");
		api.send(TestApi.withBody(MockMvcRequestBuilders.delete(room + "/members/me"), "")).fails(401, "AUTH_REQUIRED");
	}

	private long createRoom(long owner) throws Exception {
		return api.post(owner, "/api/rooms", "{\"name\": \"제주 2박\"}").data("/id").asLong();
	}

	private Result request(long userId) throws Exception {
		return api.post(userId, "/api/rooms/" + roomId + "/edit-requests", "");
	}

	private Result decide(long userId, long requestId, String body) throws Exception {
		return api.patch(userId, "/api/rooms/" + roomId + "/edit-requests/" + requestId, body);
	}

	private Result changeRole(long userId, long targetUserId, String body) throws Exception {
		return changeRoleOf(userId, memberId(targetUserId), body);
	}

	private Result changeRoleOf(long userId, long memberId, String body) throws Exception {
		return api.patch(userId, "/api/rooms/" + roomId + "/members/" + memberId, body);
	}

	private Result remove(long userId, long targetUserId) throws Exception {
		return api.delete(userId, "/api/rooms/" + roomId + "/members/" + memberId(targetUserId));
	}

	private Result leave(long userId) throws Exception {
		return api.delete(userId, "/api/rooms/" + roomId + "/members/me");
	}

	private String inviteCode() throws Exception {
		return api.get(younghee, "/api/rooms/" + roomId + "/invite").data("/code").asString();
	}

	private Result join(long userId, String code) throws Exception {
		return api.post(userId, "/api/invites/" + code + "/join", "");
	}

	private long addPlace(long userId) throws Exception {
		String word = "곳" + UUID.randomUUID().toString().substring(0, 8);
		long publicPlaceId = data.publicPlace(word, word, "제주시 1", "ETC", true);
		return api.post(userId, "/api/rooms/" + roomId + "/places",
				"{\"type\": \"PUBLIC\", \"publicPlaceId\": %d}".formatted(publicPlaceId)).data("/id").asLong();
	}

	private List<JsonNode> editRequests(long userId) throws Exception {
		JsonNode requests = api.get(userId, "/api/rooms/" + roomId + "/state").data("/editRequests");
		assertThat(requests.isArray()).isTrue();
		return requests.valueStream().toList();
	}

	private JsonNode myEditRequest(long userId) throws Exception {
		return api.get(userId, "/api/rooms/" + roomId + "/state").data("/myEditRequest");
	}

	private JsonNode myEditRequestOf(long requestId, String status) {
		return json.readTree("{\"id\": %d, \"status\": \"%s\"}".formatted(requestId, status));
	}

	/** 회의실 줄을 잠가 요청이 모두 기다리게 한 뒤 함께 풀어 준다. */
	@SafeVarargs
	private List<Result> releaseTogether(Callable<Result>... requests) throws Exception {
		try (ExecutorService pool = Executors.newFixedThreadPool(requests.length)) {
			List<Future<Result>> waiting = transaction.execute(status -> {
				jdbc.queryForList("SELECT id FROM rooms WHERE id = ? FOR UPDATE", roomId);
				List<Future<Result>> submitted = Stream.of(requests).map(pool::submit).toList();
				sleep(1000);
				assertThat(submitted).noneMatch(Future::isDone);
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

	private long memberId(long userId) {
		return jdbc.queryForObject("SELECT id FROM room_members WHERE room_id = ? AND user_id = ?", Long.class, roomId,
				userId);
	}

	private String role(long userId) {
		return jdbc.queryForObject("SELECT role FROM room_members WHERE room_id = ? AND user_id = ?", String.class, roomId,
				userId);
	}

	private List<String> statuses(long userId) {
		return jdbc.queryForList("SELECT status FROM edit_requests WHERE room_id = ? AND member_id = ? ORDER BY id",
				String.class, roomId, memberId(userId));
	}

	private int decidedCount() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM edit_requests WHERE room_id = ? AND decided_at IS NOT NULL",
				Integer.class, roomId);
	}

	private long version() {
		return jdbc.queryForObject("SELECT version FROM rooms WHERE id = ?", Long.class, roomId);
	}
}
