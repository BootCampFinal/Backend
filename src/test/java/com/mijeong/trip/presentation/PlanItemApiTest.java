package com.mijeong.trip.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import com.mijeong.RoomTestData;
import com.mijeong.TestApi;
import com.mijeong.TestApi.Result;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
class PlanItemApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	JsonMapper json;

	private RoomTestData data;
	private TestApi api;
	private long younghee;
	private long chulsoo;
	private long minsu;
	private long jisu;
	private long roomId;
	private long jisuRoomId;
	private long placeId;
	private long jisuPlaceId;

	@BeforeEach
	void 사흘_여행_회의실_두_개를_만든다() throws Exception {
		data = new RoomTestData(jdbc);
		api = new TestApi(mvc, json);
		younghee = data.user("영희");
		chulsoo = data.user("철수");
		minsu = data.user("민수");
		jisu = data.user("지수");
		roomId = createRoom(younghee);
		data.join(roomId, chulsoo, "EDITOR", "ACTIVE");
		data.join(roomId, minsu, "VIEWER", "ACTIVE");
		jisuRoomId = createRoom(jisu);
		placeId = addPlace(younghee, roomId);
		jisuPlaceId = addPlace(jisu, jisuRoomId);
	}

	@AfterEach
	void 만든_것을_지운다() {
		data.clear();
	}

	@Test
	void 담으면_번호와_새_버전이_나오고_상태에_일차와_순서대로_보인다() throws Exception {
		long undated = add(null, null).data("/id").asLong();
		long second = add(2, null).data("/id").asLong();
		Result first = add(1, null);
		long firstId = first.data("/id").asLong();

		assertThat(first.data("/version").asLong()).isEqualTo(version());
		assertThat(state(minsu).at("/planItems")).isEqualTo(json.readTree("""
				[{"id": %d, "placeId": %4$d, "dayNumber": 1, "position": 0, "startTime": null, "memo": null,
				  "createdByNickname": "영희"},
				 {"id": %d, "placeId": %4$d, "dayNumber": 2, "position": 0, "startTime": null, "memo": null,
				  "createdByNickname": "영희"},
				 {"id": %d, "placeId": %4$d, "dayNumber": null, "position": 0, "startTime": null, "memo": null,
				  "createdByNickname": "영희"}]""".formatted(firstId, second, undated, placeId)));
	}

	@Test
	void t37_같은_후보지를_같은_날에_두_번_담는다() throws Exception {
		long first = add(1, null).data("/id").asLong();
		long second = add(1, null).data("/id").asLong();

		assertDay(1, first, second);
	}

	@Test
	void t38_3일차는_되고_4일차는_400이며_아무것도_바뀌지_않는다() throws Exception {
		long item = add(3, null).data("/id").asLong();
		long version = version();

		add(4, null).fails(400, "INVALID_INPUT");
		add(0, null).fails(400, "INVALID_INPUT");
		move(item, 4, null).fails(400, "INVALID_INPUT");

		assertDay(3, item);
		assertThat(version()).isEqualTo(version);
	}

	@Test
	void 순서와_날짜를_바꾸면_다시_불러와도_그대로다() throws Exception {
		long a = add(1, null).data("/id").asLong();
		long b = add(1, null).data("/id").asLong();
		long c = add(1, b).data("/id").asLong();
		assertDay(1, a, c, b);

		assertThat(move(b, 1, a).data("")).isEqualTo(json.readTree(
				"{\"id\": %d, \"version\": %d, \"skippedFields\": []}".formatted(b, version())));
		assertDay(1, b, a, c);

		move(a, null, null).data("");
		assertDay(1, b, c);
		assertDay(null, a);

		move(a, 2, null).data("");
		assertDay(2, a);
		assertDay(null);
	}

	@Test
	void t67_다른_날이나_다른_회의실의_항목_앞을_주면_맨_끝에_놓는다() throws Exception {
		long jisuItem = api.post(jisu, "/api/rooms/" + jisuRoomId + "/plan-items", body(jisuPlaceId, 2, null))
				.data("/id").asLong();
		long a = add(2, null).data("/id").asLong();
		long third = add(3, null).data("/id").asLong();
		long moving = add(1, null).data("/id").asLong();

		move(moving, 2, third).data("");
		assertDay(2, a, moving);

		move(a, 2, jisuItem).data("");
		assertDay(2, moving, a);
		assertDay(3, third);
		assertThat(api.get(jisu, "/api/rooms/" + jisuRoomId + "/state").data("/planItems/0/position").asInt()).isZero();
	}

	@Test
	void t39_지워진_항목_앞을_주면_맨_끝에_놓는다() throws Exception {
		long a = add(2, null).data("/id").asLong();
		long deleted = add(2, null).data("/id").asLong();
		long moving = add(1, null).data("/id").asLong();
		hide("plan_items", "PLAN_ITEM", deleted);

		move(moving, 2, deleted).data("");

		assertDay(2, a, moving);
	}

	@Test
	void t68_같은_날에서_자기_자신_앞에_놓으면_순서_그대로다() throws Exception {
		long a = add(1, null).data("/id").asLong();
		long b = add(1, null).data("/id").asLong();

		move(a, 1, a).data("");

		assertDay(1, a, b);
	}

	@Test
	void t40_같은_날에_20번_동시에_담으면_0부터_19까지고_버전이_20_오른다() throws Exception {
		long version = version();

		runTogether(IntStream.range(0, 20)
				.<Callable<Result>>mapToObj(i -> () -> add(i % 2 == 0 ? younghee : chulsoo, 1, null))
				.toList());

		assertThat(ids(1)).hasSize(20).doesNotHaveDuplicates();
		assertThat(positions(1)).containsExactlyElementsOf(IntStream.range(0, 20).boxed().toList());
		assertThat(version()).isEqualTo(version + 20);
	}

	@Test
	void 두_사람이_동시에_순서와_날짜를_바꿔도_번호가_겹치거나_빠지지_않는다() throws Exception {
		List<Long> items = new ArrayList<>();
		for (int i = 0; i < 12; i++) {
			items.add(add(1, null).data("/id").asLong());
		}
		long version = version();

		runTogether(IntStream.range(0, 24)
				.<Callable<Result>>mapToObj(i -> () -> api.put(i % 2 == 0 ? younghee : chulsoo, url(items.get(i % 12)),
						"{\"dayNumber\": %d, \"beforeItemId\": %d}".formatted(1 + i % 3 / 2, items.get((i + 5) % 12))))
				.toList());

		List<Long> all = new ArrayList<>(ids(1));
		all.addAll(ids(2));
		assertThat(all).containsExactlyInAnyOrderElementsOf(items);
		for (int day = 1; day <= 2; day++) {
			assertThat(positions(day)).containsExactlyElementsOf(IntStream.range(0, ids(day).size()).boxed().toList());
		}
		assertThat(version()).isEqualTo(version + 24);
	}

	@Test
	void 뷰어는_403이고_일행이_아니면_404이며_값이_틀려도_같다() throws Exception {
		long item = add(1, null).data("/id").asLong();
		long version = version();
		String base = "/api/rooms/" + roomId + "/plan-items";

		for (String body : List.of(body(placeId, 1, null), body(placeId, 9, null), "{}")) {
			api.post(minsu, base, body).fails(403, "FORBIDDEN");
			api.post(jisu, base, body).fails(404, "NOT_FOUND");
			api.put(minsu, url(item), body).fails(403, "FORBIDDEN");
			api.put(jisu, url(item), body).fails(404, "NOT_FOUND");
		}

		assertThat(version()).isEqualTo(version);
		assertDay(1, item);
	}

	@Test
	void 다른_회의실이나_지운_후보지와_일정은_404다() throws Exception {
		long jisuItem = api.post(jisu, "/api/rooms/" + jisuRoomId + "/plan-items", body(jisuPlaceId, 1, null))
				.data("/id").asLong();
		long item = add(1, null).data("/id").asLong();
		long version = version();
		String base = "/api/rooms/" + roomId + "/plan-items";

		api.post(younghee, base, body(jisuPlaceId, 1, null)).fails(404, "NOT_FOUND");
		move(jisuItem, 1, null).fails(404, "NOT_FOUND");
		move(Long.MAX_VALUE, 1, null).fails(404, "NOT_FOUND");
		// 일차가 틀리면 대상을 찾기 전에 400이다
		api.post(younghee, base, body(jisuPlaceId, 4, null)).fails(400, "INVALID_INPUT");
		api.post(younghee, base, "{}").fails(400, "INVALID_INPUT");
		assertThat(version()).isEqualTo(version);
		assertDay(1, item);

		hide("plan_items", "PLAN_ITEM", item);
		move(item, 2, null).fails(404, "NOT_FOUND");
		assertThat(state(younghee).at("/planItems").size()).isZero();
		hide("places", "PLACE", placeId);
		add(1, null).fails(404, "NOT_FOUND");
	}

	@Test
	void 담은_사람이_나가도_닉네임이_그대로_나온다() throws Exception {
		add(chulsoo, 1, null).data("");
		jdbc.update("UPDATE room_members SET status = 'LEFT' WHERE room_id = ? AND user_id = ?", roomId, chulsoo);

		assertThat(state(younghee).at("/planItems/0/createdByNickname").asString()).isEqualTo("철수");
	}

	private long createRoom(long userId) throws Exception {
		return api.post(userId, "/api/rooms",
				"{\"name\": \"제주\", \"startDate\": \"2027-02-06\", \"endDate\": \"2027-02-08\"}").data("/id").asLong();
	}

	private long addPlace(long userId, long room) throws Exception {
		String word = "곳" + UUID.randomUUID().toString().substring(0, 8);
		long publicPlaceId = data.publicPlace(word, word, "제주시 1", "ETC", true);
		return api.post(userId, "/api/rooms/" + room + "/places",
				"{\"type\": \"PUBLIC\", \"publicPlaceId\": %d}".formatted(publicPlaceId)).data("/id").asLong();
	}

	private static String body(long place, Integer day, Long before) {
		return "{\"placeId\": %d, \"dayNumber\": %d, \"beforeItemId\": %d}".formatted(place, day, before);
	}

	private Result add(Integer day, Long before) throws Exception {
		return api.post(younghee, "/api/rooms/" + roomId + "/plan-items", body(placeId, day, before));
	}

	private Result add(long userId, Integer day, Long before) throws Exception {
		return api.post(userId, "/api/rooms/" + roomId + "/plan-items", body(placeId, day, before));
	}

	private Result move(long itemId, Integer day, Long before) throws Exception {
		return api.put(younghee, url(itemId), "{\"dayNumber\": %d, \"beforeItemId\": %d}".formatted(day, before));
	}

	private String url(long itemId) {
		return "/api/rooms/" + roomId + "/plan-items/" + itemId + "/position";
	}

	private static void runTogether(List<Callable<Result>> requests) throws Exception {
		List<Future<Result>> results;
		try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
			results = pool.invokeAll(requests);
		}
		for (Future<Result> result : results) {
			result.get().data("");
		}
	}

	/** 지우기 기능이 하는 것처럼 삭제 기록을 달아 숨긴다. */
	private void hide(String table, String type, long id) {
		jdbc.update("INSERT INTO deletions (room_id, user_id, target_type, target_id) VALUES (?, ?, ?, ?)", roomId,
				younghee, type, id);
		jdbc.update("UPDATE " + table + " SET deletion_id = (SELECT MAX(id) FROM deletions WHERE room_id = ?) WHERE id = ?",
				roomId, id);
	}

	private JsonNode state(long userId) throws Exception {
		return api.get(userId, "/api/rooms/" + roomId + "/state").data("");
	}

	private long version() throws Exception {
		return state(younghee).at("/version").asLong();
	}

	/** 상태에 나온 순서. */
	private List<JsonNode> day(Integer day) throws Exception {
		return state(younghee).at("/planItems").valueStream()
				.filter(item -> day == null ? item.at("/dayNumber").isNull() : item.at("/dayNumber").asInt() == day)
				.toList();
	}

	private List<Long> ids(Integer day) throws Exception {
		return day(day).stream().map(item -> item.at("/id").asLong()).toList();
	}

	private List<Integer> positions(Integer day) throws Exception {
		return day(day).stream().map(item -> item.at("/position").asInt()).toList();
	}

	private void assertDay(Integer day, Long... expected) throws Exception {
		assertThat(ids(day)).containsExactly(expected);
		assertThat(positions(day)).containsExactlyElementsOf(IntStream.range(0, expected.length).boxed().toList());
	}
}
