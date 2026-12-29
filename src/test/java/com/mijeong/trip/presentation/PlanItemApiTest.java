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
		move(Long.MAX_VALUE, 4, null).fails(400, "INVALID_INPUT");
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

	@Test
	void 보낸_칸만_바꾸고_null은_비우며_순서는_그대로다() throws Exception {
		long a = add(1, null).data("/id").asLong();
		long b = add(1, null).data("/id").asLong();

		assertThat(edit(b, "{\"startTime\": \"09:30\", \"memo\": \"일출 보기\"}").data("")).isEqualTo(json.readTree(
				"{\"id\": %d, \"version\": %d, \"skippedFields\": []}".formatted(b, version())));
		assertNotes(b, "09:30", "일출 보기");
		// 시간대에 따라 밀리지 않고 적은 시각 그대로 들어간다
		assertThat(jdbc.queryForObject("SELECT CAST(start_time AS CHAR) FROM plan_items WHERE id = ?", String.class, b))
				.isEqualTo("09:30:00");

		edit(b, "{\"memo\": \"해돋이 \"}").data("");
		assertNotes(b, "09:30", "해돋이 ");
		edit(b, "{\"startTime\": null}").data("");
		assertNotes(b, null, "해돋이 ");
		edit(b, "{}").data("");
		assertNotes(b, null, "해돋이 ");
		edit(b, "{\"startTime\": \"00:00\", \"memo\": null}").data("");
		assertNotes(b, "00:00", null);

		assertDay(1, a, b);
	}

	@Test
	void 같은_후보지라도_날마다_시각과_메모가_따로다() throws Exception {
		long first = add(1, null).data("/id").asLong();
		long second = add(2, null).data("/id").asLong();

		edit(first, "{\"startTime\": \"09:30\", \"memo\": \"아침\"}").data("");
		edit(second, "{\"startTime\": \"21:00\", \"memo\": \"밤\"}").data("");
		// 옮겨도 따라간다
		move(first, 3, null).data("");

		assertNotes(first, "09:30", "아침");
		assertNotes(second, "21:00", "밤");
	}

	@Test
	void t41_메모는_500자까지고_틀린_값이면_아무것도_바뀌지_않는다() throws Exception {
		long item = add(1, null).data("/id").asLong();
		edit(item, "{\"startTime\": \"09:30\", \"memo\": \"%s\"}".formatted("😀".repeat(500))).data("");
		long version = version();

		edit(item, "{\"memo\": \"%s\"}".formatted("가".repeat(501))).fails(400, "INVALID_INPUT");
		for (String time : List.of("24:00", "9:30", "09:30:00", "")) {
			edit(item, "{\"startTime\": \"%s\", \"memo\": \"새 메모\"}".formatted(time)).fails(400, "INVALID_INPUT");
		}

		assertNotes(item, "09:30", "😀".repeat(500));
		assertThat(version()).isEqualTo(version);
	}

	@Test
	void t44_한_명은_메모를_한_명은_시각을_동시에_고치면_둘_다_저장된다() throws Exception {
		List<Long> items = new ArrayList<>();
		for (int i = 0; i < 10; i++) {
			items.add(add(1, null).data("/id").asLong());
		}
		long version = version();

		runTogether(items.stream().<Callable<Result>>mapMulti((item, requests) -> {
			requests.accept(() -> edit(younghee, item, "{\"memo\": \"메모\"}"));
			requests.accept(() -> edit(chulsoo, item, "{\"startTime\": \"09:30\"}"));
		}).toList());

		for (long item : items) {
			assertNotes(item, "09:30", "메모");
		}
		assertThat(version()).isEqualTo(version + 20);
	}

	@Test
	void 두_사람이_같은_메모를_동시에_고쳐도_오류가_없고_나중_것이_남는다() throws Exception {
		long item = add(1, null).data("/id").asLong();
		long version = version();

		runTogether(IntStream.range(0, 10)
				.<Callable<Result>>mapToObj(i -> () -> edit(i % 2 == 0 ? younghee : chulsoo, item,
						"{\"memo\": \"메모 %d\"}".formatted(i)))
				.toList());
		assertThat(version()).isEqualTo(version + 10);
		assertThat(item(item).at("/memo").asString()).startsWith("메모 ");

		edit(younghee, item, "{\"memo\": \"먼저\"}").data("");
		edit(chulsoo, item, "{\"memo\": \"나중\"}").data("");
		assertNotes(item, null, "나중");
	}

	@Test
	void t42_3일차에서_빼면_1일차와_후보지는_남고_삭제_기록이_생긴다() throws Exception {
		long first = add(1, null).data("/id").asLong();
		long before = add(3, null).data("/id").asLong();
		long removed = add(3, null).data("/id").asLong();
		long after = add(3, null).data("/id").asLong();
		long version = version();

		JsonNode result = remove(younghee, removed).data("");

		assertThat(result.at("/version").asLong()).isEqualTo(version + 1).isEqualTo(version());
		assertDay(1, first);
		assertDay(3, before, after);
		assertThat(state(younghee).at("/places/0/id").asLong()).isEqualTo(placeId);
		assertThat(jdbc.queryForMap("SELECT room_id, user_id, target_type, target_id, undone_at FROM deletions WHERE id = ?",
				result.at("/undoId").asLong())).containsEntry("room_id", roomId).containsEntry("user_id", younghee)
				.containsEntry("target_type", "PLAN_ITEM").containsEntry("target_id", removed)
				.containsEntry("undone_at", null);
		// 되돌릴 때 쓰도록 있던 자리를 남겨 둔다
		assertThat(jdbc.queryForMap("SELECT day_number, position, deletion_id FROM plan_items WHERE id = ?", removed))
				.containsEntry("day_number", 3).containsEntry("position", 1)
				.containsEntry("deletion_id", result.at("/undoId").asLong());
	}

	@Test
	void t39_뺀_항목은_다시_고치거나_뺄_수_없고_그_앞에_놓으면_맨_끝이다() throws Exception {
		long a = add(1, null).data("/id").asLong();
		long removed = add(1, null).data("/id").asLong();
		long b = add(2, null).data("/id").asLong();
		remove(chulsoo, removed).data("");
		long version = version();

		edit(removed, "{\"memo\": \"늦은 메모\"}").fails(404, "NOT_FOUND");
		remove(younghee, removed).fails(404, "NOT_FOUND");
		assertThat(version()).isEqualTo(version);

		move(b, 1, removed).data("");
		assertDay(1, a, b);
	}

	@Test
	void 두_사람이_동시에_빼고_고쳐도_순서가_이어지고_같은_것은_한_번만_빠진다() throws Exception {
		List<Long> items = new ArrayList<>();
		for (int i = 0; i < 10; i++) {
			items.add(add(1, null).data("/id").asLong());
		}
		List<Callable<Integer>> requests = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			long target = items.get(i * 2);
			requests.add(() -> remove(younghee, target).status());
			requests.add(() -> remove(chulsoo, target).status());
		}

		List<Integer> statuses = new ArrayList<>();
		try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
			for (Future<Integer> status : pool.invokeAll(requests)) {
				statuses.add(status.get());
			}
		}

		assertThat(statuses).containsOnly(200, 404);
		assertThat(statuses.stream().filter(status -> status == 200)).hasSize(5);
		assertDay(1, items.get(1), items.get(3), items.get(5), items.get(7), items.get(9));
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM deletions WHERE room_id = ?", Integer.class, roomId))
				.isEqualTo(5);
	}

	@Test
	void x07_뷰어는_403이고_내보낸_사람과_남은_404이며_값이_틀려도_같다() throws Exception {
		long item = add(1, null).data("/id").asLong();
		edit(item, "{\"memo\": \"그대로\"}").data("");
		jdbc.update("UPDATE room_members SET status = 'REMOVED' WHERE room_id = ? AND user_id = ?", roomId, chulsoo);
		long version = version();

		for (String body : List.of("{\"memo\": \"바꿈\"}", "{\"startTime\": \"24:00\"}")) {
			edit(minsu, item, body).fails(403, "FORBIDDEN");
			edit(chulsoo, item, body).fails(404, "NOT_FOUND");
			edit(jisu, item, body).fails(404, "NOT_FOUND");
		}
		remove(minsu, item).fails(403, "FORBIDDEN");
		remove(chulsoo, item).fails(404, "NOT_FOUND");
		// 자기 회의실 주소에 남의 항목 번호를 넣어도 없는 것과 같다
		String other = "/api/rooms/" + jisuRoomId + "/plan-items/" + item;
		api.patch(jisu, other, "{\"memo\": \"바꿈\"}").fails(404, "NOT_FOUND");
		api.delete(jisu, other).fails(404, "NOT_FOUND");

		assertThat(version()).isEqualTo(version);
		assertNotes(item, null, "그대로");
	}

	@Test
	void t34_1일차와_3일차에_담긴_후보지를_지우면_모두_사라지고_남은_순서가_이어진다() throws Exception {
		long otherPlaceId = addPlace(younghee, roomId);
		long before = add(1, null).data("/id").asLong();
		long first = addOther(otherPlaceId, 1);
		long removed = add(3, null).data("/id").asLong();
		long third = addOther(otherPlaceId, 3);
		long undated = add(null, null).data("/id").asLong();
		remove(younghee, removed).data("");
		long again = add(3, null).data("/id").asLong();
		long version = version();

		Result deleted = deletePlace(chulsoo, placeId);
		long undoId = deleted.data("/undoId").asLong();

		assertThat(deleted.data("/version").asLong()).isEqualTo(version + 1).isEqualTo(version());
		assertThat(state(younghee).at("/places").valueStream().map(place -> place.at("/id").asLong()))
				.containsExactly(otherPlaceId);
		assertDay(1, first);
		assertDay(3, third);
		assertDay(null);
		assertThat(jdbc.queryForList("SELECT id FROM plan_items WHERE deletion_id = ? ORDER BY id", Long.class,
				undoId)).containsExactly(before, undated, again);
		// 전에 따로 뺀 항목은 그때의 삭제 기록 그대로다
		assertThat(jdbc.queryForObject("SELECT deletion_id FROM plan_items WHERE id = ?", Long.class, removed))
				.isNotEqualTo(undoId);
		assertThat(jdbc.queryForMap("SELECT user_id, target_type, target_id FROM deletions WHERE id = ?", undoId))
				.containsEntry("user_id", chulsoo).containsEntry("target_type", "PLACE")
				.containsEntry("target_id", placeId);
	}

	@Test
	void 검색으로_담았던_곳을_지우면_다시_담을_수_있다() throws Exception {
		long publicPlaceId = jdbc.queryForObject("SELECT public_place_id FROM places WHERE id = ?", Long.class,
				placeId);
		deletePlace(younghee, placeId).data("");

		long newPlaceId = api.post(younghee, "/api/rooms/" + roomId + "/places",
				"{\"type\": \"PUBLIC\", \"publicPlaceId\": %d}".formatted(publicPlaceId)).data("/id").asLong();

		assertThat(newPlaceId).isNotEqualTo(placeId);
	}

	@Test
	void 후보지_지우기는_뷰어가_403이고_남과_다른_회의실과_지운_곳은_404다() throws Exception {
		long version = version();

		deletePlace(minsu, placeId).fails(403, "FORBIDDEN");
		deletePlace(jisu, placeId).fails(404, "NOT_FOUND");
		deletePlace(younghee, jisuPlaceId).fails(404, "NOT_FOUND");
		assertThat(version()).isEqualTo(version);

		deletePlace(younghee, placeId).data("");
		deletePlace(younghee, placeId).fails(404, "NOT_FOUND");
		assertThat(version()).isEqualTo(version + 1);
	}

	@Test
	void 두_사람이_동시에_같은_후보지를_지우면_한_번만_지워진다() throws Exception {
		add(1, null).data("");
		List<Callable<Integer>> requests = List.of(() -> deletePlace(younghee, placeId).status(),
				() -> deletePlace(chulsoo, placeId).status());

		List<Integer> statuses = new ArrayList<>();
		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			for (Future<Integer> status : pool.invokeAll(requests)) {
				statuses.add(status.get());
			}
		}

		assertThat(statuses).containsExactlyInAnyOrder(200, 404);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM deletions WHERE room_id = ?", Integer.class, roomId))
				.isEqualTo(1);
	}

	private Result deletePlace(long userId, long place) throws Exception {
		return api.delete(userId, "/api/rooms/" + roomId + "/places/" + place);
	}

	private long addOther(long place, int day) throws Exception {
		return api.post(younghee, "/api/rooms/" + roomId + "/plan-items", body(place, day, null)).data("/id").asLong();
	}

	private Result edit(long itemId, String body) throws Exception {
		return edit(younghee, itemId, body);
	}

	private Result edit(long userId, long itemId, String body) throws Exception {
		return api.patch(userId, "/api/rooms/" + roomId + "/plan-items/" + itemId, body);
	}

	private Result remove(long userId, long itemId) throws Exception {
		return api.delete(userId, "/api/rooms/" + roomId + "/plan-items/" + itemId);
	}

	private JsonNode item(long itemId) throws Exception {
		return state(younghee).at("/planItems").valueStream().filter(item -> item.at("/id").asLong() == itemId)
				.findFirst().orElseThrow();
	}

	private void assertNotes(long itemId, String startTime, String memo) throws Exception {
		JsonNode item = item(itemId);
		assertThat(item.at("/startTime").isNull() ? null : item.at("/startTime").asString()).isEqualTo(startTime);
		assertThat(item.at("/memo").isNull() ? null : item.at("/memo").asString()).isEqualTo(memo);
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
