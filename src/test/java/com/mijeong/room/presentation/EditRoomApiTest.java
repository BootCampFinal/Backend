package com.mijeong.room.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;

import com.mijeong.RoomTestData;
import com.mijeong.TestApi;
import com.mijeong.TestApi.Result;
import com.mijeong.room.application.port.TripPlanPort;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
class EditRoomApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	JsonMapper json;
	@MockitoSpyBean
	TripPlanPort tripPlanPort;

	private RoomTestData data;
	private TestApi api;
	private long younghee;
	private long chulsoo;
	private long minsu;
	private long jisu;
	private long roomId;
	private long placeId;

	@BeforeEach
	void 사흘_여행_회의실을_만든다() throws Exception {
		data = new RoomTestData(jdbc);
		api = new TestApi(mvc, json);
		younghee = data.user("영희");
		chulsoo = data.user("철수");
		minsu = data.user("민수");
		jisu = data.user("지수");
		roomId = api.post(younghee, "/api/rooms", """
				{"name": "부산", "description": "바다", "startDate": "2027-02-06", "endDate": "2027-02-08"}""")
				.data("/id").asLong();
		data.join(roomId, chulsoo, "EDITOR", "ACTIVE");
		data.join(roomId, minsu, "VIEWER", "ACTIVE");
		placeId = api.post(younghee, "/api/rooms/" + roomId + "/places",
				"{\"type\": \"PIN\", \"name\": \"친구네\", \"latitude\": 35.1, \"longitude\": 129.1}")
				.data("/id").asLong();
	}

	@AfterEach
	void 만든_것을_지운다() {
		data.clear();
	}

	@Test
	void 보낸_칸만_바꾸고_설명은_null로_비운다() throws Exception {
		Result renamed = edit(chulsoo, "{\"name\": \"  부산 2박 \"}");
		assertThat(renamed.data("")).isEqualTo(json.readTree(
				"{\"id\": %d, \"version\": %d, \"movedItemCount\": 0, \"skippedFields\": []}".formatted(roomId,
						version())));
		assertRoom("부산 2박", "바다", "2027-02-06", "2027-02-08");

		edit(younghee, "{\"description\": null}").data("");
		assertRoom("부산 2박", null, "2027-02-06", "2027-02-08");

		long version = version();
		assertThat(edit(younghee, "{}").data("/version").asLong()).isEqualTo(version + 1);
		assertRoom("부산 2박", null, "2027-02-06", "2027-02-08");
	}

	@Test
	void 출발지와_도착지와_교통수단도_보낸_칸만_바꾸고_null로_비운다() throws Exception {
		edit(chulsoo, "{\"departure\": \"서울\", \"destination\": \"부산\", \"transport\": \"TRAIN\"}").data("");
		assertJourney("서울", "부산", "TRAIN");
		edit(younghee, "{\"transport\": \"PLANE\"}").data("");
		edit(younghee, "{\"name\": \"부산 2박\"}").data("");
		assertJourney("서울", "부산", "PLANE");
		edit(younghee, "{\"departure\": null, \"transport\": null}").data("");
		assertJourney(null, "부산", null);

		edit(younghee, "{\"transport\": \"plane\"}").fails(400, "INVALID_INPUT");
		edit(minsu, "{\"destination\": \"제주\"}").fails(403, "FORBIDDEN");
		assertJourney(null, "부산", null);
		assertThat(jdbc.queryForList(
				"SELECT CONCAT(field, ':', COALESCE(old_value, ''), '>', COALESCE(new_value, '')) FROM change_logs"
						+ " WHERE room_id = ? AND field IN ('departure', 'destination', 'transport')",
				String.class, roomId)).contains("destination:>부산");
	}

	private void assertJourney(String departure, String destination, String transport) {
		assertThat(jdbc.queryForMap("SELECT departure, destination, transport FROM rooms WHERE id = ?", roomId))
				.containsEntry("departure", departure).containsEntry("destination", destination)
				.containsEntry("transport", transport);
	}

	@Test
	void t14_2일로_줄이면_3일차_항목이_날짜_미정_끝으로_간다() throws Exception {
		long undated = add(null);
		long first = add(1);
		long third = add(3);
		long fourth = add(3);
		long removed = add(3);
		api.delete(younghee, "/api/rooms/" + roomId + "/plan-items/" + removed).data("");

		Result result = edit(younghee, "{\"startDate\": \"2027-02-06\", \"endDate\": \"2027-02-07\"}");

		assertThat(result.data("/movedItemCount").asInt()).isEqualTo(2);
		assertDay(1, first);
		assertDay(null, undated, third, fourth);
		// 뺀 항목은 옮기지 않는다. 되돌릴 때 API-35가 날짜 미정 칸에 놓는다
		assertThat(jdbc.queryForObject("SELECT day_number FROM plan_items WHERE id = ?", Integer.class, removed))
				.isEqualTo(3);
	}

	@Test
	void t15_시작일만_옮기면_일차와_순서가_그대로다() throws Exception {
		long first = add(1);
		long third = add(3);

		Result result = edit(younghee, "{\"startDate\": \"2027-02-11\", \"endDate\": \"2027-02-13\"}");

		assertThat(result.data("/movedItemCount").asInt()).isZero();
		assertDay(1, first);
		assertDay(3, third);
		assertRoom("부산", "바다", "2027-02-11", "2027-02-13");
	}

	@Test
	void t58_기간을_없애면_모든_날의_항목이_일차와_순서대로_날짜_미정_끝으로_간다() throws Exception {
		long third = add(3);
		long undated = add(null);
		long second = add(2);
		long first = add(1);
		long next = add(1);

		Result result = edit(younghee, "{\"startDate\": null, \"endDate\": null}");

		assertThat(result.data("/movedItemCount").asInt()).isEqualTo(4);
		assertDay(null, undated, first, next, second, third);
		assertRoom("부산", "바다", null, null);
	}

	@Test
	void 기간을_늘리면_항목은_그대로다() throws Exception {
		long third = add(3);

		Result result = edit(younghee, "{\"startDate\": \"2027-02-06\", \"endDate\": \"2027-03-07\"}");

		assertThat(result.data("/movedItemCount").asInt()).isZero();
		assertDay(3, third);
		api.post(younghee, "/api/rooms/" + roomId + "/plan-items",
				"{\"placeId\": " + placeId + ", \"dayNumber\": 30}").data("/id");
	}

	@Test
	void t08_t09_t11_t12_t13_규칙에_어긋나면_400이고_아무것도_바뀌지_않는다() throws Exception {
		long third = add(3);
		long version = version();

		for (String body : List.of("{\"name\": null}", "{\"name\": \" \"}",
				"{\"name\": \"" + "가".repeat(31) + "\"}", "{\"description\": \"" + "가".repeat(201) + "\"}",
				"{\"startDate\": \"2027-02-06\", \"endDate\": \"2027-03-08\"}",
				"{\"startDate\": \"2027-02-06\", \"endDate\": \"2027-02-05\"}",
				"{\"startDate\": \"2027-02-06\", \"endDate\": null}", "{\"startDate\": \"2027-02-06\"}",
				"{\"endDate\": \"2027-02-07\"}", "{\"startDate\": null}",
				"{\"startDate\": \"2027-02-30\", \"endDate\": \"2027-03-01\"}")) {
			edit(younghee, body).fails(400, "INVALID_INPUT");
		}

		assertThat(version()).isEqualTo(version);
		assertRoom("부산", "바다", "2027-02-06", "2027-02-08");
		assertDay(3, third);
		edit(younghee, "{\"name\": \"" + "가".repeat(30) + "\"}").data("");
	}

	@Test
	void 뷰어는_403이고_일행이_아니면_404이며_값이_틀려도_같다() throws Exception {
		long left = data.user("길동");
		data.join(roomId, left, "EDITOR", "LEFT");
		long version = version();

		for (String body : List.of("{\"name\": \"바꿈\"}", "{\"name\": \"\"}")) {
			edit(minsu, body).fails(403, "FORBIDDEN");
			edit(jisu, body).fails(404, "NOT_FOUND");
			edit(left, body).fails(404, "NOT_FOUND");
		}
		api.patch(younghee, "/api/rooms/" + Long.MAX_VALUE, "{}").fails(404, "NOT_FOUND");
		assertThat(version()).isEqualTo(version);
	}

	@Test
	void 일정을_옮기다_실패하면_기간도_버전도_그대로다() throws Exception {
		long third = add(3);
		long version = version();
		doAnswer(invocation -> {
			invocation.callRealMethod();
			throw new IllegalStateException("옮긴 뒤 실패");
		}).when(tripPlanPort).moveItemsAfter(anyLong(), anyInt());

		edit(younghee, "{\"startDate\": null, \"endDate\": null}").fails(500, "INTERNAL_ERROR");

		assertThat(version()).isEqualTo(version);
		assertRoom("부산", "바다", "2027-02-06", "2027-02-08");
		assertDay(3, third);
	}

	@Test
	void 두_사람이_다른_칸을_동시에_고치면_둘_다_남는다() throws Exception {
		for (int round = 0; round < 5; round++) {
			String name = "이름" + round;
			String description = "설명" + round;
			runTogether(List.of(() -> edit(younghee, "{\"name\": \"" + name + "\"}").status(),
					() -> edit(chulsoo, "{\"description\": \"" + description + "\"}").status()));

			assertRoom(name, description, "2027-02-06", "2027-02-08");
		}
	}

	@Test
	void 줄이는_동안_마지막_날에_담아도_기간_밖에_남는_항목이_없다() throws Exception {
		List<Callable<Integer>> requests = new ArrayList<>();
		requests.add(
				() -> edit(younghee, "{\"startDate\": \"2027-02-06\", \"endDate\": \"2027-02-07\"}").status());
		for (int i = 0; i < 6; i++) {
			requests.add(() -> api.post(chulsoo, "/api/rooms/" + roomId + "/plan-items",
					"{\"placeId\": " + placeId + ", \"dayNumber\": 3}").status());
		}

		List<Integer> statuses = runTogether(requests);

		// 먼저 담긴 것은 옮겨지고, 줄인 뒤에 온 것은 400이다
		assertThat(statuses.get(0)).isEqualTo(200);
		assertThat(statuses).isSubsetOf(200, 400);
		assertThat(day(3)).isEmpty();
		assertThat(day(null)).hasSize((int) statuses.stream().skip(1).filter(status -> status == 200).count());
	}

	private static List<Integer> runTogether(List<Callable<Integer>> requests) throws Exception {
		List<Integer> statuses = new ArrayList<>();
		try (ExecutorService pool = Executors.newFixedThreadPool(requests.size())) {
			for (Future<Integer> status : pool.invokeAll(requests)) {
				statuses.add(status.get());
			}
		}
		return statuses;
	}

	private Result edit(long userId, String body) throws Exception {
		return api.patch(userId, "/api/rooms/" + roomId, body);
	}

	private long add(Integer dayNumber) throws Exception {
		return api.post(younghee, "/api/rooms/" + roomId + "/plan-items",
				"{\"placeId\": " + placeId + ", \"dayNumber\": " + dayNumber + "}").data("/id").asLong();
	}

	private void assertRoom(String name, String description, String startDate, String endDate) throws Exception {
		JsonNode room = state().at("/room");
		assertThat(room.at("/name").asString()).isEqualTo(name);
		assertThat(text(room.at("/description"))).isEqualTo(description);
		assertThat(text(room.at("/startDate"))).isEqualTo(startDate);
		assertThat(text(room.at("/endDate"))).isEqualTo(endDate);
	}

	private static String text(JsonNode node) {
		return node.isNull() ? null : node.asString();
	}

	/** 그 칸의 항목이 이 순서로 있고 순서 번호가 0부터 이어지는지 본다. */
	private void assertDay(Integer dayNumber, Long... ids) throws Exception {
		List<JsonNode> items = day(dayNumber);
		assertThat(items.stream().map(item -> item.at("/id").asLong())).containsExactly(ids);
		for (int position = 0; position < items.size(); position++) {
			assertThat(items.get(position).at("/position").asInt()).isEqualTo(position);
		}
	}

	private List<JsonNode> day(Integer dayNumber) throws Exception {
		return state().at("/planItems").valueStream()
				.filter(item -> dayNumber == null ? item.at("/dayNumber").isNull()
						: !item.at("/dayNumber").isNull() && item.at("/dayNumber").asInt() == dayNumber)
				.toList();
	}

	private JsonNode state() throws Exception {
		return api.get(younghee, "/api/rooms/{roomId}/state", roomId).data("");
	}

	private long version() {
		return jdbc.queryForObject("SELECT version FROM rooms WHERE id = ?", Long.class, roomId);
	}
}
