package com.mijeong.trip.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import com.mijeong.RoomTestData;
import com.mijeong.TestApi;
import com.mijeong.TestApi.Result;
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
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@SpringBootTest
@AutoConfigureMockMvc
class EditPlaceApiTest {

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
	private long placeId;

	@BeforeEach
	void 핀이_하나_있는_회의실을_만든다() throws Exception {
		data = new RoomTestData(jdbc);
		api = new TestApi(mvc, json);
		younghee = data.user("영희");
		chulsoo = data.user("철수");
		minsu = data.user("민수");
		jisu = data.user("지수");
		roomId = createRoom(younghee);
		data.join(roomId, chulsoo, "EDITOR", "ACTIVE");
		data.join(roomId, minsu, "VIEWER", "ACTIVE");
		placeId = addPin(younghee, roomId);
	}

	@AfterEach
	void 만든_것을_지운다() {
		data.clear();
	}

	@Test
	void 칸을_하나씩_고치면_보내지_않은_칸은_그대로다() throws Exception {
		long folderId = api.post(younghee, "/api/rooms/" + roomId + "/folders", "{\"name\": \"가볼 곳\"}").data("/id")
				.asLong();
		long tagId = state(younghee, roomId).at("/tags/2/id").asLong();
		ObjectNode expected = (ObjectNode) place();

		assertEdit("{\"name\": \" 해운대 바다 \"}", expected.put("name", "해운대 바다"));
		assertEdit("{\"description\": \"노을\"}", expected.put("description", "노을"));
		assertEdit("{\"tagId\": %d}".formatted(tagId), expected.put("tagId", tagId));
		assertEdit("{\"folderId\": %d}".formatted(folderId), expected.put("folderId", folderId));
		assertEdit("{\"latitude\": 35.1234567, \"longitude\": 129.5}",
				expected.put("latitude", 35.1234567).put("longitude", 129.5));
		assertEdit("{}", expected);
		assertEdit("{\"name\": null, \"tagId\": null}", expected);
		assertEdit("{\"description\": null}", expected.putNull("description"));
	}

	@Test
	void 폴더를_옮기고_이름을_고쳐도_일정은_그대로다() throws Exception {
		api.post(younghee, "/api/rooms/" + roomId + "/plan-items",
				"{\"placeId\": %d, \"dayNumber\": 2}".formatted(placeId)).data("/id");
		long folderId = api.post(younghee, "/api/rooms/" + roomId + "/folders", "{\"name\": \"가볼 곳\"}").data("/id")
				.asLong();
		JsonNode before = state(younghee, roomId).at("/planItems");

		edit(chulsoo, "{\"folderId\": %d, \"name\": \"새 이름\"}".formatted(folderId)).data("");

		assertThat(state(younghee, roomId).at("/planItems")).isEqualTo(before);
		assertThat(before.size()).isOne();
	}

	@Test
	void t31_위도와_경도_중_하나만_보내거나_값이_틀리면_400이고_아무것도_안_바뀐다() throws Exception {
		JsonNode before = state(younghee, roomId);

		for (String body : List.of("{\"latitude\": 33.5}", "{\"longitude\": 126.5}",
				"{\"name\": \"바뀌면 안 됨\", \"latitude\": 33.5}", "{\"latitude\": 91, \"longitude\": 126.5}",
				"{\"latitude\": 33.5, \"longitude\": 181}", "{\"name\": \"  \"}",
				"{\"name\": \"%s\"}".formatted("가".repeat(101)), "{\"description\": \"%s\"}".formatted("가".repeat(501)),
				"{\"description\": 5}")) {
			edit(younghee, body).fails(400, "INVALID_INPUT");
		}

		assertThat(state(younghee, roomId)).isEqualTo(before);
	}

	@Test
	void t45_두_명이_같은_이름을_고치면_둘_다_성공하고_나중_것이_남는다() throws Exception {
		long version = state(younghee, roomId).at("/version").asLong();

		edit(younghee, "{\"name\": \"영희\"}").data("");
		edit(chulsoo, "{\"name\": \"철수\"}").data("");

		assertThat(place().at("/name").asString()).isEqualTo("철수");
		assertThat(state(younghee, roomId).at("/version").asLong()).isEqualTo(version + 2);
	}

	@Test
	void 두_명이_동시에_다른_칸을_고치면_둘_다_남는다() throws Exception {
		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			for (int i = 0; i < 10; i++) {
				String name = "이름" + i;
				String description = "설명" + i;
				List<Callable<JsonNode>> calls = new ArrayList<>();
				calls.add(() -> edit(younghee, "{\"name\": \"%s\"}".formatted(name)).data(""));
				calls.add(() -> edit(chulsoo, "{\"description\": \"%s\"}".formatted(description)).data(""));

				for (Future<JsonNode> done : pool.invokeAll(calls)) {
					done.get();
				}

				assertThat(place().at("/name").asString()).isEqualTo(name);
				assertThat(place().at("/description").asString()).isEqualTo(description);
			}
		}
	}

	@Test
	void x08_다른_회의실의_후보지_태그_폴더와_지운_후보지는_404다() throws Exception {
		long otherRoom = createRoom(jisu);
		long otherPlace = addPin(jisu, otherRoom);
		JsonNode other = state(jisu, otherRoom);
		JsonNode before = state(younghee, roomId);

		api.patch(younghee, "/api/rooms/" + roomId + "/places/" + otherPlace, "{\"name\": \"남의 것\"}").fails(404,
				"NOT_FOUND");
		edit(younghee, "{\"tagId\": %d}".formatted(other.at("/tags/0/id").asLong())).fails(404, "NOT_FOUND");
		edit(younghee, "{\"folderId\": %d}".formatted(other.at("/folders/0/id").asLong())).fails(404, "NOT_FOUND");

		assertThat(state(younghee, roomId)).isEqualTo(before);
		assertThat(state(jisu, otherRoom)).isEqualTo(other);

		api.delete(younghee, "/api/rooms/" + roomId + "/places/" + placeId).data("");
		edit(younghee, "{\"name\": \"지운 것\"}").fails(404, "NOT_FOUND");
	}

	@Test
	void 뷰어는_403이고_일행이_아니면_404다() throws Exception {
		edit(minsu, "{\"name\": \"x\"}").fails(403, "FORBIDDEN");
		edit(jisu, "{\"name\": \"x\"}").fails(404, "NOT_FOUND");

		assertThat(place().at("/name").asString()).isEqualTo("친구네");
	}

	private void assertEdit(String body, JsonNode expected) throws Exception {
		long version = state(younghee, roomId).at("/version").asLong();

		JsonNode result = edit(chulsoo, body).data("");

		assertThat(result).isEqualTo(json.readTree(
				"{\"id\": %d, \"version\": %d, \"skippedFields\": []}".formatted(placeId, version + 1)));
		assertThat(place()).isEqualTo(json.readTree(json.writeValueAsString(expected)));
	}

	private Result edit(long userId, String body) throws Exception {
		return api.patch(userId, "/api/rooms/" + roomId + "/places/" + placeId, body);
	}

	private JsonNode place() throws Exception {
		return state(younghee, roomId).at("/places/0");
	}

	private JsonNode state(long userId, long room) throws Exception {
		return api.get(userId, "/api/rooms/" + room + "/state").data("");
	}

	private long createRoom(long userId) throws Exception {
		return api.post(userId, "/api/rooms",
				"{\"name\": \"제주\", \"startDate\": \"2027-02-06\", \"endDate\": \"2027-02-08\"}").data("/id")
				.asLong();
	}

	private long addPin(long userId, long room) throws Exception {
		return api.post(userId, "/api/rooms/" + room + "/places",
				"{\"type\": \"PIN\", \"name\": \"친구네\", \"latitude\": 33.5, \"longitude\": 126.5}").data("/id")
				.asLong();
	}
}
