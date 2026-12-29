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
class TagApiTest {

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

	@BeforeEach
	void 회의실을_만든다() throws Exception {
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
	}

	@AfterEach
	void 만든_것을_지운다() {
		data.clear();
	}

	@Test
	void 만든_태그는_CUSTOM이고_그_회의실에서만_보인다() throws Exception {
		long version = state().at("/version").asLong();

		Result created = createTag(chulsoo, roomId, " 야경 ");
		long tagId = created.data("/id").asLong();

		JsonNode after = state();
		assertThat(created.data("/version").asLong()).isEqualTo(version + 1).isEqualTo(after.at("/version").asLong());
		JsonNode tag = after.at("/tags/5");
		assertThat(tag.at("/id").asLong()).isEqualTo(tagId);
		assertThat(tag.at("/name").asString()).isEqualTo("야경");
		assertThat(tag.at("/code").asString()).isEqualTo("CUSTOM");
		assertThat(api.get(jisu, "/api/rooms/" + jisuRoomId + "/state").data("/tags").size()).isEqualTo(5);
		createTag(jisu, jisuRoomId, "야경").data("");
	}

	@Test
	void 같은_회의실에_같은_이름은_409이고_아무것도_바뀌지_않는다() throws Exception {
		createTag(younghee, roomId, "Bar").data("");
		JsonNode before = state();

		createTag(younghee, roomId, " Bar ").fails(409, "CONFLICT");
		createTag(younghee, roomId, "bar").fails(409, "CONFLICT");
		createTag(younghee, roomId, "카페").fails(409, "CONFLICT");

		assertThat(state()).isEqualTo(before);
	}

	@Test
	void 이름은_1자에서_10자까지다() throws Exception {
		String url = "/api/rooms/" + roomId + "/tags";

		api.post(younghee, url, "{}").fails(400, "INVALID_INPUT");
		createTag(younghee, roomId, "   ").fails(400, "INVALID_INPUT");
		createTag(younghee, roomId, "가".repeat(11)).fails(400, "INVALID_INPUT");
		createTag(younghee, roomId, "가".repeat(10)).data("");
		createTag(younghee, roomId, "🌙".repeat(10)).data("");
	}

	@Test
	void t32_t63_태그를_지우면_숨긴_후보지까지_기타로_바뀐다() throws Exception {
		long tagId = createTag(younghee, roomId, "야경").data("/id").asLong();
		long shown = addPlace(tagId).data("/id").asLong();
		long hidden = addPlace(tagId).data("/id").asLong();
		long cafe = addPlace(tagId("CAFE")).data("/id").asLong();
		api.delete(younghee, "/api/rooms/" + roomId + "/places/" + hidden).data("");
		long version = state().at("/version").asLong();

		Result deleted = deleteTag(chulsoo, roomId, tagId);

		JsonNode after = state();
		assertThat(deleted.data("/version").asLong()).isEqualTo(version + 1).isEqualTo(after.at("/version").asLong());
		assertThat(after.at("/tags").valueStream().map(tag -> tag.at("/id").asLong())).doesNotContain(tagId);
		assertThat(after.at("/places").valueStream().map(place -> place.at("/id").asLong()))
				.containsExactly(shown, cafe);
		assertThat(after.at("/places").valueStream().map(place -> place.at("/tagId").asLong()))
				.containsExactly(tagId("ETC"), tagId("CAFE"));
		assertThat(jdbc.queryForObject("SELECT tag_id FROM places WHERE id = ?", Long.class, hidden))
				.isEqualTo(tagId("ETC"));
		addPlace(tagId).fails(404, "NOT_FOUND");
		deleteTag(younghee, roomId, tagId).fails(404, "NOT_FOUND");
		createTag(younghee, roomId, "야경").data("");
	}

	@Test
	void t33_처음부터_있는_태그를_지우면_409이고_아무것도_바뀌지_않는다() throws Exception {
		JsonNode before = state();

		for (String code : List.of("SIGHT", "FOOD", "CAFE", "SHOP", "ETC")) {
			deleteTag(younghee, roomId, tagId(code)).fails(409, "CONFLICT");
		}

		assertThat(state()).isEqualTo(before);
	}

	@Test
	void 뷰어는_403이고_남과_다른_회의실의_태그는_404다() throws Exception {
		long tagId = createTag(younghee, roomId, "야경").data("/id").asLong();
		long jisuTagId = createTag(jisu, jisuRoomId, "야경").data("/id").asLong();
		JsonNode before = state();

		createTag(minsu, roomId, "노을").fails(403, "FORBIDDEN");
		deleteTag(minsu, roomId, tagId).fails(403, "FORBIDDEN");
		createTag(jisu, roomId, "노을").fails(404, "NOT_FOUND");
		deleteTag(jisu, roomId, tagId).fails(404, "NOT_FOUND");
		deleteTag(younghee, roomId, jisuTagId).fails(404, "NOT_FOUND");

		assertThat(state()).isEqualTo(before);
	}

	@Test
	void 두_사람이_동시에_같은_이름을_만들면_하나만_생긴다() throws Exception {
		List<Callable<Integer>> requests = List.of(() -> createTag(younghee, roomId, "야경").status(),
				() -> createTag(chulsoo, roomId, "야경").status());

		List<Integer> statuses = new ArrayList<>();
		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			for (Future<Integer> status : pool.invokeAll(requests)) {
				statuses.add(status.get());
			}
		}

		assertThat(statuses).containsExactlyInAnyOrder(200, 409);
		assertThat(state().at("/tags").size()).isEqualTo(6);
	}

	private long createRoom(long userId) throws Exception {
		return api.post(userId, "/api/rooms",
				"{\"name\": \"제주\", \"startDate\": \"2027-02-06\", \"endDate\": \"2027-02-08\"}").data("/id")
				.asLong();
	}

	private Result createTag(long userId, long room, String name) throws Exception {
		return api.post(userId, "/api/rooms/" + room + "/tags", "{\"name\": \"%s\"}".formatted(name));
	}

	private Result deleteTag(long userId, long room, long tag) throws Exception {
		return api.delete(userId, "/api/rooms/" + room + "/tags/" + tag);
	}

	private Result addPlace(long tag) throws Exception {
		String word = "곳" + UUID.randomUUID().toString().substring(0, 8);
		long publicPlaceId = data.publicPlace(word, word, "제주시 1", "ETC", true);
		return api.post(younghee, "/api/rooms/" + roomId + "/places",
				"{\"type\": \"PUBLIC\", \"publicPlaceId\": %d, \"tagId\": %d}".formatted(publicPlaceId, tag));
	}

	private long tagId(String code) throws Exception {
		return state().at("/tags").valueStream().filter(tag -> tag.at("/code").asString().equals(code)).findFirst()
				.orElseThrow().at("/id").asLong();
	}

	private JsonNode state() throws Exception {
		return api.get(younghee, "/api/rooms/" + roomId + "/state").data("");
	}
}
