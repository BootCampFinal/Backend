package com.mijeong.room.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;

import com.mijeong.RoomTestData;
import com.mijeong.TestApi;
import com.mijeong.TestApi.Result;
import com.mijeong.room.application.port.TripPlanPort;
import com.mijeong.room.domain.repository.RoomRepository;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/** API-10. 영희가 방장, 철수가 편집자, 민수가 뷰어다. 지수는 다른 회의실의 방장이다. */
@SpringBootTest
@AutoConfigureMockMvc
class DeleteRoomApiTest {

	private static final List<String> TABLES = List.of("folders", "tags", "places", "plan_items", "deletions",
			"room_members", "invites", "edit_requests", "change_logs");

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	JsonMapper json;
	@Autowired
	TransactionTemplate transaction;
	@MockitoSpyBean
	TripPlanPort tripPlanPort;
	@MockitoSpyBean
	RoomRepository roomRepository;

	private RoomTestData data;
	private TestApi api;
	private long younghee;
	private long chulsoo;
	private long minsu;
	private long jisu;
	private long roomId;
	private long otherRoomId;
	private long placeId;

	@BeforeEach
	void 회의실을_만든다() throws Exception {
		data = new RoomTestData(jdbc);
		api = new TestApi(mvc, json);
		younghee = data.user("영희");
		chulsoo = data.user("철수");
		minsu = data.user("민수");
		jisu = data.user("지수");
		roomId = createRoom(younghee, "부산 2박");
		otherRoomId = createRoom(jisu, "부산 2박");
		data.join(roomId, chulsoo, "EDITOR", "ACTIVE");
		data.join(roomId, minsu, "VIEWER", "ACTIVE");
		placeId = addPin(younghee, roomId, "친구네");
	}

	@AfterEach
	void 만든_것을_지운다() {
		data.clear();
	}

	@Test
	void t59_숨긴_것까지_딸린_것이_하나도_남지_않고_다른_회의실은_그대로다() throws Exception {
		// 직접 만든 태그를 단 후보지, 일정, 지운 후보지, 지운 폴더, 뺀 일정, 권한 요청
		long tagId = api.post(chulsoo, url(roomId, "/tags"), "{\"name\": \"야경\"}").data("/id").asLong();
		long folderId = api.post(chulsoo, url(roomId, "/folders"), "{\"name\": \"둘째 날\"}").data("/id").asLong();
		api.patch(chulsoo, url(roomId, "/places/" + placeId), "{\"tagId\": " + tagId + "}").data("");
		long deletedPlace = addPin(chulsoo, roomId, "지운 곳");
		add(deletedPlace);
		api.delete(chulsoo, url(roomId, "/places/" + deletedPlace)).data("");
		add(placeId);
		api.delete(chulsoo, url(roomId, "/plan-items/" + add(placeId))).data("");
		long inFolder = addPin(chulsoo, roomId, "폴더와 함께 지운 곳");
		api.patch(chulsoo, url(roomId, "/places/" + inFolder), "{\"folderId\": " + folderId + "}").data("");
		api.delete(chulsoo, url(roomId, "/folders/" + folderId)).data("");
		api.post(minsu, url(roomId, "/edit-requests"), "").data("");
		TABLES.forEach(table -> assertThat(count(table, roomId)).as(table).isPositive());
		List<Integer> other = counts(otherRoomId);
		String code = jdbc.queryForObject("SELECT code FROM invites WHERE room_id = ?", String.class, roomId);
		List<Long> deletionIds = jdbc.queryForList("SELECT id FROM deletions WHERE room_id = ?", Long.class, roomId);

		assertThat(delete(younghee, "부산 2박").data("").isNull()).isTrue();

		TABLES.forEach(table -> assertThat(count(table, roomId)).as(table).isZero());
		for (long deletionId : deletionIds) {
			assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM deletion_moved_places WHERE deletion_id = ?",
					Integer.class, deletionId)).isZero();
		}
		assertThat(count("rooms", roomId)).isZero();
		assertThat(counts(otherRoomId)).isEqualTo(other);
		for (long member : List.of(younghee, chulsoo, minsu)) {
			assertThat(api.get(member, "/api/rooms").data("/rooms").size()).isZero();
			api.get(member, url(roomId, "/state")).fails(404, "NOT_FOUND");
		}
		api.get(jisu, "/api/invites/" + code).fails(404, "NOT_FOUND");
		api.post(jisu, "/api/invites/" + code + "/join", "").fails(404, "NOT_FOUND");
		delete(younghee, "부산 2박").fails(404, "NOT_FOUND");
	}

	@Test
	void t16_이름이_한_글자라도_다르면_400이고_회의실은_그대로다() throws Exception {
		List<Integer> before = counts(roomId);

		for (String name : List.of("부산 3박", "부산2박", "부산 2박 ", "")) {
			Result result = delete(younghee, name);
			result.fails(400, "INVALID_INPUT");
			assertThat(result.body().at("/error/fieldErrors/0/field").asString()).isEqualTo("name");
		}
		api.post(younghee, url(roomId, "/delete"), "{}").fails(400, "INVALID_INPUT");

		assertThat(counts(roomId)).isEqualTo(before);
		assertThat(count("rooms", roomId)).isOne();
	}

	@Test
	void x04_방장이_아니면_403이고_일행이_아니면_404이며_이름이_틀려도_같다() throws Exception {
		List<Integer> before = counts(roomId);

		for (String name : List.of("부산 2박", "틀림")) {
			delete(chulsoo, name).fails(403, "FORBIDDEN");
			delete(minsu, name).fails(403, "FORBIDDEN");
			delete(jisu, name).fails(404, "NOT_FOUND");
		}

		assertThat(counts(roomId)).isEqualTo(before);
		assertThat(count("rooms", roomId)).isOne();
	}

	@Test
	void 지우다_실패하면_아무것도_지워지지_않는다() throws Exception {
		List<Integer> before = counts(roomId);
		doAnswer(invocation -> {
			invocation.callRealMethod();
			throw new IllegalStateException("지운 뒤 실패");
		}).when(tripPlanPort).deleteAll(anyLong());

		delete(younghee, "부산 2박").fails(500, "INTERNAL_ERROR");

		assertThat(counts(roomId)).isEqualTo(before);
		assertThat(count("rooms", roomId)).isOne();
	}

	@Test
	void 지우는_동안_편집자가_담으면_기다렸다가_404이고_남는_자료가_없다() throws Exception {
		try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
			AtomicReference<Future<Integer>> adding = new AtomicReference<>();
			doAnswer(invocation -> {
				invocation.callRealMethod();
				// 여행 계획은 지웠고 회의실은 아직 있는 순간에 담는다. 잠그지 않으면 여기서 저장되어 남는다
				CountDownLatch locking = whenLocking();
				adding.set(pool.submit(() -> api.post(chulsoo, url(roomId, "/places"), pin("늦게 담은 곳")).status()));
				assertThat(locking.await(10, TimeUnit.SECONDS)).isTrue();
				assertThatThrownBy(() -> adding.get().get(500, TimeUnit.MILLISECONDS))
						.isInstanceOf(TimeoutException.class);
				return null;
			}).when(tripPlanPort).deleteAll(anyLong());

			delete(younghee, "부산 2박").data("");

			assertThat(adding.get().get(10, TimeUnit.SECONDS)).isEqualTo(404);
		}
		TABLES.forEach(table -> assertThat(count(table, roomId)).as(table).isZero());
	}

	@Test
	void 지우는_동안_일행이_닉네임을_바꿔도_된다() throws Exception {
		try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
			Future<Integer> renaming = transaction.execute(status -> {
				// 회의실을 지웠지만 아직 커밋하지 않아, 닉네임 바꾸기는 이 회의실을 일행 목록에서 읽고 잠그려 한다
				jdbc.update("DELETE FROM places WHERE room_id = ?", roomId);
				jdbc.update("DELETE FROM folders WHERE room_id = ?", roomId);
				jdbc.update("DELETE FROM tags WHERE room_id = ?", roomId);
				jdbc.update("DELETE FROM rooms WHERE id = ?", roomId);
				CountDownLatch locking = whenLocking();
				Future<Integer> request = pool
						.submit(() -> api.patch(chulsoo, "/api/me", "{\"nickname\": \"철수2\"}").status());
				await(locking);
				return request;
			});

			assertThat(renaming.get(10, TimeUnit.SECONDS)).isEqualTo(200);
		}
		assertThat(jdbc.queryForObject("SELECT nickname FROM users WHERE id = ?", String.class, chulsoo))
				.isEqualTo("철수2");
	}

	/** 이 뒤에 누가 회의실을 잠그려 하면 열린다. */
	private CountDownLatch whenLocking() {
		CountDownLatch locking = new CountDownLatch(1);
		doAnswer(invocation -> {
			locking.countDown();
			return invocation.callRealMethod();
		}).when(roomRepository).lock(roomId);
		return locking;
	}

	private long createRoom(long owner, String name) throws Exception {
		return api.post(owner, "/api/rooms",
				"{\"name\": \"%s\", \"startDate\": \"2027-02-06\", \"endDate\": \"2027-02-08\"}".formatted(name))
				.data("/id").asLong();
	}

	private Result delete(long userId, String name) throws Exception {
		return api.post(userId, url(roomId, "/delete"), "{\"name\": \"" + name + "\"}");
	}

	private long addPin(long userId, long room, String name) throws Exception {
		return api.post(userId, url(room, "/places"), pin(name)).data("/id").asLong();
	}

	private static String pin(String name) {
		return "{\"type\": \"PIN\", \"name\": \"" + name + "\", \"latitude\": 35.1, \"longitude\": 129.1}";
	}

	private long add(long place) throws Exception {
		return api.post(chulsoo, url(roomId, "/plan-items"), "{\"placeId\": " + place + ", \"dayNumber\": 1}")
				.data("/id").asLong();
	}

	private static String url(long room, String rest) {
		return "/api/rooms/" + room + rest;
	}

	private int count(String table, long room) {
		String column = table.equals("rooms") ? "id" : "room_id";
		return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?", Integer.class, room);
	}

	private List<Integer> counts(long room) {
		return TABLES.stream().map(table -> count(table, room)).toList();
	}

	private static void await(CountDownLatch latch) {
		try {
			assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}
}
