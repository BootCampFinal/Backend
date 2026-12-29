package com.mijeong.trip.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import com.mijeong.RoomTestData;
import com.mijeong.TestApi;
import com.mijeong.TestApi.Result;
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
class PinPlaceApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	JsonMapper json;

	private RoomTestData data;
	private TestApi api;
	private long younghee;
	private long minsu;
	private long jisu;
	private long roomId;

	@BeforeEach
	void 회의실을_만든다() throws Exception {
		data = new RoomTestData(jdbc);
		api = new TestApi(mvc, json);
		younghee = data.user("영희");
		minsu = data.user("민수");
		jisu = data.user("지수");
		roomId = api.post(younghee, "/api/rooms",
				"{\"name\": \"제주\", \"startDate\": \"2027-02-06\", \"endDate\": \"2027-02-08\"}").data("/id")
				.asLong();
		data.join(roomId, minsu, "VIEWER", "ACTIVE");
	}

	@AfterEach
	void 만든_것을_지운다() {
		data.clear();
	}

	@Test
	void 태그와_폴더를_안_고르면_기타와_기본_폴더에_담기고_위치가_그대로다() throws Exception {
		Result added = add(younghee, """
				{"type": "PIN", "name": " 친구네 집 ", "latitude": 35.1601234, "longitude": 129.1650001}""");

		JsonNode state = state();
		JsonNode place = state.at("/places/0");
		assertThat(added.data("/version").asLong()).isEqualTo(2).isEqualTo(state.at("/version").asLong());
		assertThat(place.at("/id").asLong()).isEqualTo(added.data("/id").asLong());
		assertThat(place.at("/name").asString()).isEqualTo("친구네 집");
		assertThat(place.at("/latitude").asDouble()).isEqualTo(35.1601234);
		assertThat(place.at("/longitude").asDouble()).isEqualTo(129.1650001);
		assertThat(place.at("/source").asString()).isEqualTo("PIN");
		assertThat(place.at("/address").isNull()).isTrue();
		assertThat(place.at("/description").isNull()).isTrue();
		assertThat(place.at("/tagId").asLong()).isEqualTo(tagId(state, "ETC"));
		assertThat(place.at("/folderId").asLong()).isEqualTo(state.at("/folders/0/id").asLong());
	}

	@Test
	void 고른_태그와_폴더와_설명이_들어가고_같은_곳을_또_담을_수_있다() throws Exception {
		long folderId = api.post(younghee, "/api/rooms/" + roomId + "/folders", "{\"name\": \"가볼 곳\"}").data("/id")
				.asLong();
		long tagId = tagId(state(), "CAFE");
		String body = """
				{"type": "PIN", "name": "%s", "latitude": -90, "longitude": 180, "description": "%s",
				 "tagId": %d, "folderId": %d, "publicPlaceId": 1}"""
				.formatted("😀".repeat(100), "가".repeat(500), tagId, folderId);

		add(younghee, body).data("");
		add(younghee, body).data("");

		JsonNode places = state().at("/places");
		assertThat(places.size()).isEqualTo(2);
		assertThat(places.at("/0/tagId").asLong()).isEqualTo(tagId);
		assertThat(places.at("/0/folderId").asLong()).isEqualTo(folderId);
		assertThat(places.at("/0/description").asString()).isEqualTo("가".repeat(500));
		assertThat(places.at("/0/latitude").asDouble()).isEqualTo(-90);
		assertThat(places.at("/0/longitude").asDouble()).isEqualTo(180);
	}

	@Test
	void t30_이름_없이_핀을_찍으면_400이다() throws Exception {
		for (String name : new String[] { "null", "\"\"", "\"  \"", "\"" + "가".repeat(101) + "\"" }) {
			rejected("{\"type\": \"PIN\", \"name\": %s, \"latitude\": 33.5, \"longitude\": 126.5}".formatted(name));
		}
		rejected("{\"type\": \"PIN\", \"latitude\": 33.5, \"longitude\": 126.5}");
	}

	@Test
	void t31_위도와_경도_중_하나만_보내면_400이다() throws Exception {
		rejected("{\"type\": \"PIN\", \"name\": \"친구네\", \"latitude\": 33.5}");
		rejected("{\"type\": \"PIN\", \"name\": \"친구네\", \"longitude\": 126.5}");
	}

	@Test
	void t81_위치_없이_이름만_적거나_범위를_벗어나면_400이다() throws Exception {
		rejected("{\"type\": \"PIN\", \"name\": \"친구네\"}");
		for (String position : new String[] { "90.0000001, 126.5", "-90.1, 126.5", "33.5, 180.1", "33.5, -180.1",
				"1e400, 126.5" }) {
			String[] value = position.split(", ");
			rejected("{\"type\": \"PIN\", \"name\": \"친구네\", \"latitude\": %s, \"longitude\": %s}"
					.formatted(value[0], value[1]));
		}
		rejected("{\"type\": \"PIN\", \"name\": \"친구네\", \"latitude\": 33.5, \"longitude\": 126.5, \"description\": \"%s\"}"
				.formatted("가".repeat(501)));
	}

	@Test
	void 뷰어는_403이고_일행이_아니면_404다() throws Exception {
		String body = "{\"type\": \"PIN\", \"name\": \"친구네\", \"latitude\": 33.5, \"longitude\": 126.5}";

		add(minsu, body).fails(403, "FORBIDDEN");
		add(jisu, body).fails(404, "NOT_FOUND");

		assertThat(state().at("/places").size()).isZero();
	}

	private void rejected(String body) throws Exception {
		add(younghee, body).fails(400, "INVALID_INPUT");
		assertThat(state().at("/places").size()).isZero();
		assertThat(state().at("/version").asLong()).isOne();
	}

	private Result add(long userId, String body) throws Exception {
		return api.post(userId, "/api/rooms/" + roomId + "/places", body);
	}

	private JsonNode state() throws Exception {
		return api.get(younghee, "/api/rooms/" + roomId + "/state").data("");
	}

	private static long tagId(JsonNode state, String code) {
		return state.at("/tags").valueStream().filter(tag -> tag.at("/code").asString().equals(code)).findFirst()
				.orElseThrow().at("/id").asLong();
	}
}
