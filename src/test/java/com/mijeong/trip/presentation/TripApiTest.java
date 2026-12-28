package com.mijeong.trip.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import com.mijeong.RoomTestData;
import com.mijeong.TestApi;
import com.mijeong.TestApi.Result;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import java.util.stream.Stream;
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
class TripApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	JsonMapper json;

	/** 다른 자료와 겹치지 않는 이름. */
	private final String word = "곳" + UUID.randomUUID().toString().substring(0, 8);
	private RoomTestData data;
	private TestApi api;
	private long younghee;
	private long minsu;
	private long jisu;
	private long roomId;
	private long jisuRoomId;

	@BeforeEach
	void 회의실_두_개를_만든다() throws Exception {
		data = new RoomTestData(jdbc);
		api = new TestApi(mvc, json);
		younghee = data.user("영희");
		minsu = data.user("민수");
		jisu = data.user("지수");
		roomId = api.post(younghee, "/api/rooms", "{\"name\": \"제주\"}").data("/id").asLong();
		data.join(roomId, minsu, "VIEWER", "ACTIVE");
		jisuRoomId = api.post(jisu, "/api/rooms", "{\"name\": \"지수의 제주\"}").data("/id").asLong();
	}

	@AfterEach
	void 만든_것을_지운다() {
		data.clear();
	}

	@Test
	void t76_띄어쓰기와_기호와_대소문자가_달라도_찾고_영업하지_않는_곳은_빼고_없으면_빈_배열이다() throws Exception {
		long open = data.publicPlace(word + " Sea-카페", word + "Sea카페", null, "CAFE", true);
		data.publicPlace(word + " Sea-카페 닫음", word + "Sea카페닫음", null, "CAFE", false);

		for (String q : List.of(word + "Sea카페", " " + word + " SEA 카-페% ", word.toUpperCase() + "sea카페")) {
			assertThat(ids(search(q, null))).as(q).contains(open);
		}
		assertThat(search(word, null).data("")).isEqualTo(json.readTree("""
				{"items": [{"publicPlaceId": %d, "name": "%s Sea-카페", "address": null, "latitude": 33.4996213,
				  "longitude": 126.5311884, "alreadyAdded": false}], "hasNext": false}""".formatted(open, word)));
		assertThat(search(word + "없는곳", null).data("/items").size()).isZero();
	}

	@Test
	void 검색어로_시작하는_이름이_먼저고_15개씩_겹치지_않게_나온다() throws Exception {
		long middle = place("가 " + word);
		List<Long> same = IntStream.range(0, 14).mapToObj(i -> place(word)).toList();

		Result only = search(word, 1);
		assertThat(ids(only)).containsExactlyElementsOf(Stream.concat(same.stream(), Stream.of(middle)).toList());
		assertThat(only.data("/hasNext").asBoolean()).isFalse();

		long sixteenth = place("나 " + word);
		assertThat(ids(search(word, 1))).isEqualTo(ids(only));
		assertThat(search(word, 1).data("/hasNext").asBoolean()).isTrue();
		assertThat(ids(search(word, 2))).containsExactly(sixteenth);
		assertThat(search(word, 2).data("/hasNext").asBoolean()).isFalse();
		assertThat(search(word, Integer.MAX_VALUE).data("/items").size()).isZero();
	}

	@Test
	void 검색어나_쪽_번호가_틀리면_400이다() throws Exception {
		String url = "/api/rooms/" + roomId + "/place-search";
		for (String q : List.of("", "  ", "-%_!", "가".repeat(51))) {
			api.get(younghee, url + "?q={q}", q).fails(400, "INVALID_INPUT");
		}
		api.get(younghee, url).fails(400, "INVALID_INPUT");
		api.get(younghee, url + "?q=가&page=0").fails(400, "INVALID_INPUT");
		api.get(younghee, url + "?q={q}", "가".repeat(50)).data("/items");
	}

	@Test
	void t28_담으면_공공_자료의_값이_저장되고_상태와_검색에_보인다() throws Exception {
		long placeId = data.publicPlace(word + " 식당", word + "식당", "제주시 1", "FOOD", true);

		Result added = add(younghee, roomId, """
				{"type": "PUBLIC", "publicPlaceId": %d, "name": "가짜", "latitude": 1, "longitude": 2}""".formatted(placeId));
		assertThat(added.data("/version").asLong()).isEqualTo(2);

		JsonNode state = state(minsu);
		assertThat(state.at("/version").asLong()).isEqualTo(2);
		assertThat(state.at("/places")).isEqualTo(json.readTree("""
				[{"id": %d, "folderId": %d, "tagId": %d, "name": "%s 식당", "address": "제주시 1", "latitude": 33.4996213,
				  "longitude": 126.5311884, "description": null, "source": "PUBLIC", "publicPlaceId": %d,
				  "createdByNickname": "영희"}]""".formatted(added.data("/id").asLong(), state.at("/folders/0/id").asLong(),
				tagId(state, "FOOD"), word, placeId)));
		assertThat(search(word, null).data("/items/0/alreadyAdded").asBoolean()).isTrue();
		assertThat(api.get(jisu, "/api/rooms/" + jisuRoomId + "/place-search?q={q}", word)
				.data("/items/0/alreadyAdded").asBoolean()).isFalse();
	}

	@Test
	void 폴더와_태그와_설명을_골라_담는다() throws Exception {
		long folder = createFolder(younghee, "맛집").data("/id").asLong();
		long tag = tagId(state(younghee), "SHOP");

		add(younghee, roomId, """
				{"type": "PUBLIC", "publicPlaceId": %d, "folderId": %d, "tagId": %d, "description": " 꼭 가기 "}"""
				.formatted(place(word), folder, tag)).data("");

		JsonNode place = state(younghee).at("/places/0");
		assertThat(place.at("/folderId").asLong()).isEqualTo(folder);
		assertThat(place.at("/tagId").asLong()).isEqualTo(tag);
		assertThat(place.at("/description").asString()).isEqualTo("꼭 가기");
	}

	@Test
	void t29_이미_담은_곳은_409이고_지운_것은_다시_담을_수_있다() throws Exception {
		long placeId = place(word);
		long added = add(younghee, roomId, publicPlace(placeId)).data("/id").asLong();

		add(younghee, roomId, publicPlace(placeId)).fails(409, "CONFLICT");
		assertThat(state(younghee).at("/version").asLong()).isEqualTo(2);

		hide("places", added);
		assertThat(state(younghee).at("/places").size()).isZero();
		assertThat(search(word, null).data("/items/0/alreadyAdded").asBoolean()).isFalse();
		add(younghee, roomId, publicPlace(placeId)).data("");
	}

	@Test
	void 두_사람이_같은_곳을_동시에_담으면_하나만_들어간다() throws Exception {
		long chulsoo = data.user("철수");
		data.join(roomId, chulsoo, "EDITOR", "ACTIVE");
		String body = publicPlace(place(word));

		List<Future<Result>> results = new ArrayList<>();
		try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
			for (int i = 0; i < 8; i++) {
				long user = i % 2 == 0 ? younghee : chulsoo;
				results.add(pool.submit(() -> add(user, roomId, body)));
			}
		}
		List<Integer> statuses = new ArrayList<>();
		for (Future<Result> result : results) {
			statuses.add(result.get().status());
		}
		assertThat(statuses).containsExactlyInAnyOrder(200, 409, 409, 409, 409, 409, 409, 409);
		assertThat(state(younghee).at("/places").size()).isOne();
		assertThat(state(younghee).at("/version").asLong()).isEqualTo(2);
	}

	@Test
	void t66_이름이_101자인_곳도_잘리지_않는다() throws Exception {
		String name = word + "가".repeat(101 - word.length());
		add(younghee, roomId, publicPlace(place(name))).data("");

		assertThat(state(younghee).at("/places/0/name").asString()).isEqualTo(name).hasSize(101);
	}

	@Test
	void t26_담은_사람이_나가도_닉네임이_그대로_나온다() throws Exception {
		long chulsoo = data.user("철수");
		data.join(roomId, chulsoo, "EDITOR", "ACTIVE");
		add(chulsoo, roomId, publicPlace(place(word))).data("");
		jdbc.update("UPDATE room_members SET status = 'LEFT' WHERE room_id = ? AND user_id = ?", roomId, chulsoo);

		assertThat(state(younghee).at("/places/0/createdByNickname").asString()).isEqualTo("철수");
	}

	@Test
	void x03_뷰어는_403이고_일행이_아니면_404이며_값이_틀려도_같다() throws Exception {
		long folder = state(younghee).at("/folders/0/id").asLong();
		String base = "/api/rooms/" + roomId;
		for (String body : List.of(publicPlace(place(word)), "{}")) {
			add(minsu, roomId, body).fails(403, "FORBIDDEN");
			add(jisu, roomId, body).fails(404, "NOT_FOUND");
		}
		for (String body : List.of("{\"name\": \"맛집\"}", "{}")) {
			api.post(minsu, base + "/folders", body).fails(403, "FORBIDDEN");
			api.post(jisu, base + "/folders", body).fails(404, "NOT_FOUND");
			api.patch(minsu, base + "/folders/" + folder, body).fails(403, "FORBIDDEN");
			api.patch(jisu, base + "/folders/" + folder, body).fails(404, "NOT_FOUND");
		}
		for (String query : List.of("?q=가", "")) {
			api.get(minsu, base + "/place-search" + query).fails(403, "FORBIDDEN");
			api.get(jisu, base + "/place-search" + query).fails(404, "NOT_FOUND");
		}

		assertUnchanged();
	}

	@Test
	void x09_다른_회의실의_폴더와_태그는_404이고_저장되지_않는다() throws Exception {
		JsonNode other = api.get(jisu, "/api/rooms/" + jisuRoomId + "/state").data("");
		long folder = other.at("/folders/0/id").asLong();
		long placeId = place(word);

		add(younghee, roomId, "{\"type\": \"PUBLIC\", \"publicPlaceId\": %d, \"folderId\": %d}".formatted(placeId, folder))
				.fails(404, "NOT_FOUND");
		add(younghee, roomId, "{\"type\": \"PUBLIC\", \"publicPlaceId\": %d, \"tagId\": %d}".formatted(placeId,
				tagId(other, "FOOD"))).fails(404, "NOT_FOUND");
		api.patch(younghee, "/api/rooms/" + roomId + "/folders/" + folder, "{\"name\": \"남의 것\"}").fails(404, "NOT_FOUND");

		assertUnchanged();
		assertThat(api.get(jisu, "/api/rooms/" + jisuRoomId + "/state").data("")).isEqualTo(other);
	}

	@Test
	void 담는_값이_틀리면_400이고_없는_곳은_404다() throws Exception {
		long placeId = place(word);
		for (String body : List.of("{}", "{\"type\": \"PUBLIC\"}", "{\"type\": \"NAVER\", \"publicPlaceId\": %d}".formatted(placeId),
				"{\"type\": \"PIN\", \"name\": \"친구네\", \"latitude\": 33.5, \"longitude\": 126.5}",
				"{\"type\": \"PUBLIC\", \"publicPlaceId\": %d, \"description\": \"%s\"}".formatted(placeId, "가".repeat(501)))) {
			add(younghee, roomId, body).fails(400, "INVALID_INPUT");
		}
		add(younghee, roomId, publicPlace(Long.MAX_VALUE)).fails(404, "NOT_FOUND");

		assertUnchanged();
	}

	@Test
	void 폴더를_만들고_이름을_바꾼다() throws Exception {
		Result created = createFolder(younghee, " 맛집 ");
		assertThat(created.data("/version").asLong()).isEqualTo(2);
		long folder = created.data("/id").asLong();
		long basic = state(younghee).at("/folders/0/id").asLong();

		assertThat(rename(folder, "부산 맛집").data("")).isEqualTo(json.readTree(
				"{\"id\": %d, \"version\": 3, \"skippedFields\": []}".formatted(folder)));
		rename(basic, "모두").data("");

		assertThat(state(younghee).at("/folders")).isEqualTo(json.readTree("""
				[{"id": %d, "name": "모두", "isDefault": true}, {"id": %d, "name": "부산 맛집", "isDefault": false}]"""
				.formatted(basic, folder)));
	}

	@Test
	void 폴더_이름은_30자까지고_지운_폴더에는_아무것도_할_수_없다() throws Exception {
		long folder = createFolder(younghee, "😀".repeat(30)).data("/id").asLong();
		for (String name : List.of("", "  ", "가".repeat(31))) {
			createFolder(younghee, name).fails(400, "INVALID_INPUT");
			rename(folder, name).fails(400, "INVALID_INPUT");
		}
		hide("folders", folder);

		rename(folder, "되살리기").fails(404, "NOT_FOUND");
		add(younghee, roomId, "{\"type\": \"PUBLIC\", \"publicPlaceId\": %d, \"folderId\": %d}".formatted(place(word), folder))
				.fails(404, "NOT_FOUND");
		assertThat(state(younghee).at("/folders").size()).isOne();
		assertThat(state(younghee).at("/version").asLong()).isEqualTo(2);
	}

	private void assertUnchanged() throws Exception {
		JsonNode state = state(younghee);
		assertThat(state.at("/version").asLong()).isOne();
		assertThat(state.at("/places").size()).isZero();
		assertThat(state.at("/folders").size()).isOne();
	}

	private long place(String name) {
		return data.publicPlace(name, name.replace(" ", ""), "제주시 1", "ETC", true);
	}

	private static String publicPlace(long publicPlaceId) {
		return "{\"type\": \"PUBLIC\", \"publicPlaceId\": %d}".formatted(publicPlaceId);
	}

	/** 지우기 기능이 하는 것처럼 삭제 기록을 달아 숨긴다. */
	private void hide(String table, long id) {
		jdbc.update("INSERT INTO deletions (room_id, user_id, target_type, target_id) VALUES (?, ?, ?, ?)", roomId, younghee,
				table.equals("places") ? "PLACE" : "FOLDER", id);
		jdbc.update("UPDATE " + table + " SET deletion_id = (SELECT MAX(id) FROM deletions WHERE room_id = ?) WHERE id = ?",
				roomId, id);
	}

	private Result search(String q, Integer page) throws Exception {
		return api.get(younghee, "/api/rooms/" + roomId + "/place-search?q={q}" + (page == null ? "" : "&page=" + page), q);
	}

	private static List<Long> ids(Result search) {
		return search.data("/items").valueStream().map(item -> item.at("/publicPlaceId").asLong()).toList();
	}

	private Result add(long userId, long room, String body) throws Exception {
		return api.post(userId, "/api/rooms/" + room + "/places", body);
	}

	private Result createFolder(long userId, String name) throws Exception {
		return api.post(userId, "/api/rooms/" + roomId + "/folders", "{\"name\": \"" + name + "\"}");
	}

	private Result rename(long folderId, String name) throws Exception {
		return api.patch(younghee, "/api/rooms/" + roomId + "/folders/" + folderId, "{\"name\": \"" + name + "\"}");
	}

	private JsonNode state(long userId) throws Exception {
		return api.get(userId, "/api/rooms/" + roomId + "/state").data("");
	}

	private static long tagId(JsonNode state, String code) {
		return state.at("/tags").valueStream().filter(tag -> tag.at("/code").asString().equals(code)).findFirst()
				.orElseThrow().at("/id").asLong();
	}
}
