package com.mijeong.history.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import com.mijeong.RoomTestData;
import com.mijeong.TestApi;
import java.util.ArrayList;
import java.util.List;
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

/** 고치고 지우고 되돌린 것의 기록. */
@SpringBootTest
@AutoConfigureMockMvc
class ChangeEditApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	JsonMapper json;

	private RoomTestData data;
	private TestApi api;
	private long younghee;
	private long roomId;
	private long placeId;

	@BeforeEach
	void 후보지가_하나_있는_사흘_여행_회의실을_만든다() throws Exception {
		data = new RoomTestData(jdbc);
		api = new TestApi(mvc, json);
		younghee = data.user("영희");
		roomId = api.post(younghee, "/api/rooms",
				"{\"name\": \"부산\", \"startDate\": \"2027-01-01\", \"endDate\": \"2027-01-03\"}").data("/id").asLong();
		placeId = api.post(younghee, url("/places"),
				"{\"type\": \"PIN\", \"name\": \"해운대\", \"latitude\": 35.1, \"longitude\": 129.1}").data("/id").asLong();
	}

	@AfterEach
	void 만든_것을_지운다() {
		data.clear();
	}

	/** T-71 */
	@Test
	void 후보지_이름을_고치면_전_이름과_새_이름이_한_줄로_남는다() throws Exception {
		editPlace("{\"name\": \"광안리\"}");

		assertThat(since(1)).containsExactly("영희 UPDATE PLACE 광안리 name 해운대 광안리");
	}

	@Test
	void 후보지의_여러_칸을_고치면_칸마다_한_줄이고_폴더와_태그는_이름으로_적는다() throws Exception {
		long folderId = create("/folders", "맛집");
		long tagId = create("/tags", "야경");
		String body = """
				{"description": "밤에", "latitude": 35.123456789, "longitude": 129.2, "folderId": %d, "tagId": %d}"""
				.formatted(folderId, tagId);
		editPlace(body);

		assertThat(since(3)).containsExactlyInAnyOrder(
				"영희 UPDATE PLACE 해운대 description null 밤에",
				"영희 UPDATE PLACE 해운대 location 35.1,129.1 35.1234568,129.2",
				"영희 UPDATE PLACE 해운대 folderId 기본 맛집",
				"영희 UPDATE PLACE 해운대 tagId 기타 야경");

		editPlace(body); // T-74: 같은 값
		assertThat(since(7)).isEmpty();
	}

	@Test
	void 일분_안에_위치를_되돌리면_줄이_지워진다() throws Exception {
		editPlace("{\"latitude\": 35.2, \"longitude\": 129.1}");
		editPlace("{\"latitude\": 35.1, \"longitude\": 129.1}");

		assertThat(since(1)).isEmpty();
	}

	@Test
	void 지웠다가_되돌린_뒤에_고친_것은_앞의_줄에_합치지_않는다() throws Exception {
		editPlace("{\"name\": \"광안리\"}");
		undo(remove("/places/" + placeId));
		editPlace("{\"name\": \"송정\"}");

		assertThat(since(1)).containsExactly(
				"영희 UPDATE PLACE 광안리 name 해운대 광안리",
				"영희 DELETE PLACE 광안리 null null null",
				"영희 UNDO PLACE 광안리 null null null",
				"영희 UPDATE PLACE 송정 name 광안리 송정");
	}

	/** T-75 */
	@Test
	void 두_날짜에_담긴_후보지를_지우면_삭제_한_줄이고_되돌리면_되돌린_한_줄이다() throws Exception {
		addItem(1);
		addItem(2);
		long undoId = remove("/places/" + placeId);
		assertThat(since(3)).containsExactly("영희 DELETE PLACE 해운대 null null null");

		undo(undoId);
		assertThat(since(4)).containsExactly("영희 UNDO PLACE 해운대 null null null");
	}

	@Test
	void 폴더를_지우고_되돌리면_든_것은_적지_않고_한_줄씩_남는다() throws Exception {
		long folderId = create("/folders", "맛집");
		editPlace("{\"folderId\": " + folderId + "}");
		addItem(1);
		long undoId = remove("/folders/" + folderId);
		assertThat(since(4)).containsExactly("영희 DELETE FOLDER 맛집 null null null");

		undo(undoId);
		assertThat(since(5)).containsExactly("영희 UNDO FOLDER 맛집 null null null");
	}

	@Test
	void 일정에서_뺀_것을_되돌리면_후보지_이름으로_남는다() throws Exception {
		long undoId = remove("/plan-items/" + addItem(1));
		undo(undoId);

		assertThat(since(3)).containsExactly("영희 UNDO PLAN_ITEM 해운대 null null null");
	}

	@Test
	void 태그를_만들고_지우면_한_줄씩이고_기타로_바뀐_후보지는_적지_않는다() throws Exception {
		long tagId = create("/tags", "야경");
		editPlace("{\"tagId\": " + tagId + "}");
		api.delete(younghee, url("/tags/" + tagId)).data("/version");

		assertThat(since(1)).containsExactly(
				"영희 CREATE TAG 야경 null null null",
				"영희 UPDATE PLACE 해운대 tagId 기타 야경",
				"영희 DELETE TAG 야경 null null null");
	}

	@Test
	void 회의실_정보를_고치면_칸마다_남고_기간을_줄여_옮겨진_일정은_적지_않는다() throws Exception {
		addItem(3);
		api.patch(younghee, url(""), "{\"name\": \"제주\", \"description\": \"첫 여행\"}").data("/version");
		api.patch(younghee, url(""), "{\"startDate\": \"2027-01-01\", \"endDate\": \"2027-01-02\"}").data("/version");

		assertThat(since(2)).containsExactlyInAnyOrder(
				"영희 UPDATE ROOM 제주 name 부산 제주",
				"영희 UPDATE ROOM 제주 description null 첫 여행",
				"영희 UPDATE ROOM 제주 endDate 2027-01-03 2027-01-02");
	}

	@Test
	void 후보지를_지웠다가_되돌린_뒤에_고친_일정_메모는_앞의_줄에_합치지_않는다() throws Exception {
		long itemId = addItem(1);
		api.patch(younghee, url("/plan-items/" + itemId), "{\"memo\": \"일출\"}").data("/version");
		undo(remove("/places/" + placeId));
		api.patch(younghee, url("/plan-items/" + itemId), "{\"memo\": \"산책\"}").data("/version");

		assertThat(since(2)).containsExactly(
				"영희 UPDATE PLAN_ITEM 해운대 memo null 일출",
				"영희 DELETE PLACE 해운대 null null null",
				"영희 UNDO PLACE 해운대 null null null",
				"영희 UPDATE PLAN_ITEM 해운대 memo 일출 산책");
	}

	@Test
	void 폴더를_지웠다가_되돌린_뒤에_고친_후보지는_앞의_줄에_합치지_않는다() throws Exception {
		long folderId = create("/folders", "맛집");
		editPlace("{\"folderId\": " + folderId + "}");
		editPlace("{\"name\": \"광안리\"}");
		undo(remove("/folders/" + folderId));
		editPlace("{\"name\": \"송정\"}");

		assertThat(since(3)).containsExactly(
				"영희 UPDATE PLACE 광안리 name 해운대 광안리",
				"영희 DELETE FOLDER 맛집 null null null",
				"영희 UNDO FOLDER 맛집 null null null",
				"영희 UPDATE PLACE 송정 name 광안리 송정");
	}

	@Test
	void 태그가_지워진_뒤에_고른_태그는_앞의_줄에_합치지_않는다() throws Exception {
		long night = create("/tags", "야경");
		long walk = create("/tags", "산책");
		editPlace("{\"tagId\": " + night + "}");
		api.delete(younghee, url("/tags/" + night)).data("/version");
		editPlace("{\"tagId\": " + walk + "}");

		assertThat(since(3)).containsExactly(
				"영희 UPDATE PLACE 해운대 tagId 기타 야경",
				"영희 DELETE TAG 야경 null null null",
				"영희 UPDATE PLACE 해운대 tagId 기타 산책");
	}

	@Test
	void 다른_폴더를_지워도_폴더_이름을_이어_고친_것은_한_줄로_합친다() throws Exception {
		long food = create("/folders", "맛집");
		long shopping = create("/folders", "쇼핑");
		api.patch(younghee, url("/folders/" + food), "{\"name\": \"맛집 모음\"}").data("/version");
		remove("/folders/" + shopping);
		api.patch(younghee, url("/folders/" + food), "{\"name\": \"제주 맛집\"}").data("/version");

		assertThat(since(3)).containsExactly(
				"영희 UPDATE FOLDER 제주 맛집 name 맛집 제주 맛집",
				"영희 DELETE FOLDER 쇼핑 null null null");
	}

	/** 오래된 것부터 앞의 몇 줄을 뺀 나머지. */
	private List<String> since(int skip) throws Exception {
		JsonNode items = api.get(younghee, url("/changes")).data("/items");
		List<String> lines = new ArrayList<>();
		items.forEach(item -> lines.add(0, String.join(" ", List.of("nickname", "action", "targetType", "targetName",
				"field", "oldValue", "newValue").stream()
				.map(key -> item.at("/" + key).isNull() ? "null" : item.at("/" + key).asString()).toList())));
		return lines.subList(skip, lines.size());
	}

	private String url(String rest) {
		return "/api/rooms/" + roomId + rest;
	}

	private long create(String path, String name) throws Exception {
		return api.post(younghee, url(path), "{\"name\": \"" + name + "\"}").data("/id").asLong();
	}

	private void editPlace(String body) throws Exception {
		api.patch(younghee, url("/places/" + placeId), body).data("/version");
	}

	private long addItem(int day) throws Exception {
		return api.post(younghee, url("/plan-items"), "{\"placeId\": " + placeId + ", \"dayNumber\": " + day + "}")
				.data("/id").asLong();
	}

	private long remove(String path) throws Exception {
		return api.delete(younghee, url(path)).data("/undoId").asLong();
	}

	private void undo(long undoId) throws Exception {
		api.post(younghee, url("/undos/" + undoId), "").data("/version");
	}
}
