package com.mijeong.history.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.mijeong.RoomTestData;
import com.mijeong.TestApi;
import com.mijeong.TestApi.Result;
import com.mijeong.trip.application.usecase.FolderCommandUseCase;
import java.time.Instant;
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
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
class ChangeApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	JsonMapper json;
	@Autowired
	TransactionTemplate transaction;
	@Autowired
	FolderCommandUseCase folderCommandUseCase;

	private RoomTestData data;
	private TestApi api;
	private long younghee;
	private long chulsoo;
	private long minsu;
	private long jisu;
	private long roomId;

	@BeforeEach
	void 사흘_여행_회의실을_만든다() throws Exception {
		data = new RoomTestData(jdbc);
		api = new TestApi(mvc, json);
		younghee = data.user("영희");
		chulsoo = data.user("철수");
		minsu = data.user("민수");
		jisu = data.user("지수");
		roomId = api.post(younghee, "/api/rooms",
				"{\"name\": \"부산\", \"startDate\": \"2027-01-01\", \"endDate\": \"2027-01-03\"}").data("/id").asLong();
		data.join(roomId, chulsoo, "EDITOR", "ACTIVE");
		data.join(roomId, minsu, "VIEWER", "ACTIVE");
		api.post(jisu, "/api/rooms", "{\"name\": \"제주\"}").data("/id");
	}

	@AfterEach
	void 만든_것을_지운다() {
		data.clear();
	}

	@Test
	void 폴더를_만들고_이름을_바꾸면_새_이름과_전_값이_남는다() throws Exception {
		long folderId = createFolder("맛집");
		renameFolder(younghee, folderId, "  카페  ");

		JsonNode items = changes(minsu).at("/items");

		assertThat(items.size()).isEqualTo(2);
		assertLine(items.get(0), "영희", "UPDATE", "FOLDER", folderId, "카페", "name", "맛집", "카페");
		assertLine(items.get(1), "영희", "CREATE", "FOLDER", folderId, "맛집", null, null, null);
		assertThat(Instant.parse(items.get(0).at("/changedAt").asString())).isBefore(Instant.now().plusSeconds(1));
		assertThat(changes(minsu).at("/hasNext").asBoolean()).isFalse();
	}

	@Test
	void 담고_옮기고_빼면_후보지_이름으로_남고_따라_밀린_항목은_적지_않는다() throws Exception {
		long placeId = pin("해운대");
		long first = addItem(placeId, "1");
		long second = addItem(placeId, "1");
		move(second, "1", String.valueOf(first)); // 같은 날에서 순서만
		move(second, "1", String.valueOf(first)); // 자리 그대로
		move(second, "null", "null");
		api.delete(younghee, "/api/rooms/" + roomId + "/plan-items/" + first).data("/undoId");

		JsonNode items = changes(younghee).at("/items");

		assertThat(items.size()).isEqualTo(6);
		assertLine(items.get(0), "영희", "DELETE", "PLAN_ITEM", first, "해운대", null, null, null);
		assertLine(items.get(1), "영희", "MOVE", "PLAN_ITEM", second, "해운대", "dayNumber", "1", null);
		assertLine(items.get(2), "영희", "MOVE", "PLAN_ITEM", second, "해운대", "dayNumber", "1", "1");
		assertLine(items.get(3), "영희", "CREATE", "PLAN_ITEM", second, "해운대", null, null, null);
		assertLine(items.get(4), "영희", "CREATE", "PLAN_ITEM", first, "해운대", null, null, null);
		assertLine(items.get(5), "영희", "CREATE", "PLACE", placeId, "해운대", null, null, null);
	}

	/** T-72, F-SYNC-05 완료 기준 */
	@Test
	void 두_사람이_같은_메모를_차례로_고치면_덮인_내용과_바꾼_사람이_남는다() throws Exception {
		long itemId = addItem(pin("해운대"), "1");
		edit(younghee, itemId, "{\"memo\": \"일출 보기\"}");
		edit(chulsoo, itemId, "{\"memo\": \"점심 먹고 산책\"}");

		JsonNode items = changes(younghee).at("/items");

		assertLine(items.get(0), "철수", "UPDATE", "PLAN_ITEM", itemId, "해운대", "memo", "일출 보기", "점심 먹고 산책");
		assertLine(items.get(1), "영희", "UPDATE", "PLAN_ITEM", itemId, "해운대", "memo", null, "일출 보기");
	}

	/** T-73 */
	@Test
	void 같은_사람이_1분_안에_같은_칸을_이어_고치면_한_줄이고_사이에_다른_사람이_고치면_합치지_않는다() throws Exception {
		long itemId = addItem(pin("해운대"), "1");
		edit(younghee, itemId, "{\"memo\": \"a\"}");
		edit(younghee, itemId, "{\"startTime\": \"09:30\"}"); // 다른 칸이 끼어도 합친다
		edit(younghee, itemId, "{\"memo\": \"b\"}");

		JsonNode merged = updates();
		assertThat(merged.size()).isEqualTo(2);
		assertLine(merged.get(0), "영희", "UPDATE", "PLAN_ITEM", itemId, "해운대", "startTime", null, "09:30");
		assertLine(merged.get(1), "영희", "UPDATE", "PLAN_ITEM", itemId, "해운대", "memo", null, "b");

		edit(chulsoo, itemId, "{\"memo\": \"c\"}");
		edit(younghee, itemId, "{\"memo\": \"d\"}");

		JsonNode items = updates();
		assertThat(items.size()).isEqualTo(4);
		assertLine(items.get(0), "영희", "UPDATE", "PLAN_ITEM", itemId, "해운대", "memo", "c", "d");
		assertLine(items.get(1), "철수", "UPDATE", "PLAN_ITEM", itemId, "해운대", "memo", "b", "c");
	}

	@Test
	void 마지막_기록에서_1분이_지난_뒤에_고치면_새_줄이다() throws Exception {
		long folderId = createFolder("a");
		renameFolder(younghee, folderId, "b");
		jdbc.update("UPDATE change_logs SET changed_at = changed_at - INTERVAL 61 SECOND WHERE room_id = ?", roomId);
		renameFolder(younghee, folderId, "c");

		assertThat(updates().size()).isEqualTo(2);
	}

	@Test
	void 일분_안에_처음_값으로_되돌리면_줄이_지워지고_내용은_저장된다() throws Exception {
		long itemId = addItem(pin("해운대"), "1");
		edit(younghee, itemId, "{\"memo\": \"a\"}");
		edit(chulsoo, itemId, "{\"memo\": \"b\"}");
		edit(younghee, itemId, "{\"memo\": \"c\"}");
		edit(younghee, itemId, "{\"memo\": \"b\"}");

		JsonNode items = updates();
		assertThat(items.size()).isEqualTo(2);
		assertLine(items.get(0), "철수", "UPDATE", "PLAN_ITEM", itemId, "해운대", "memo", "a", "b");
		assertThat(jdbc.queryForObject("SELECT memo FROM plan_items WHERE id = ?", String.class, itemId))
				.isEqualTo("b");
	}

	/** T-74 */
	@Test
	void 같은_값으로_다시_저장하면_기록이_늘지_않는다() throws Exception {
		long folderId = createFolder("맛집");
		long itemId = addItem(pin("해운대"), "1");
		edit(younghee, itemId, "{\"memo\": \"a\", \"startTime\": \"09:30\"}");
		int before = changes(younghee).at("/items").size();

		edit(chulsoo, itemId, "{\"memo\": \"a\", \"startTime\": \"09:30\"}");
		renameFolder(chulsoo, folderId, "맛집");

		assertThat(changes(younghee).at("/items").size()).isEqualTo(before);
	}

	@Test
	void 두_사람이_같은_메모를_동시에_고치면_두_줄이_이어진다() throws Exception {
		long itemId = addItem(pin("해운대"), "1");
		ExecutorService executor = Executors.newFixedThreadPool(2);
		try {
			List<Callable<Result>> calls = new ArrayList<>();
			calls.add(() -> api.patch(younghee, itemUrl(itemId), "{\"memo\": \"영희\"}"));
			calls.add(() -> api.patch(chulsoo, itemUrl(itemId), "{\"memo\": \"철수\"}"));
			for (Future<Result> future : executor.invokeAll(calls)) {
				future.get().data("/version");
			}
		} finally {
			executor.shutdown();
		}

		JsonNode items = updates();

		assertThat(items.size()).isEqualTo(2);
		assertThat(items.get(1).at("/oldValue").isNull()).isTrue();
		assertThat(items.get(0).at("/oldValue").asString()).isEqualTo(items.get(1).at("/newValue").asString());
	}

	@Test
	void 최근_것부터_50개씩_보내고_before로_다음_쪽을_받는다() throws Exception {
		for (int i = 1; i <= 50; i++) {
			createFolder("폴더" + i);
		}
		assertThat(changes(younghee).at("/hasNext").asBoolean()).isFalse();
		createFolder("폴더51");

		JsonNode first = changes(younghee);
		long last = first.at("/items/49/id").asLong();
		JsonNode next = api.get(younghee, "/api/rooms/" + roomId + "/changes?before=" + last).data("");

		assertThat(first.at("/items").size()).isEqualTo(50);
		assertThat(first.at("/items/0/targetName").asString()).isEqualTo("폴더51");
		assertThat(first.at("/hasNext").asBoolean()).isTrue();
		assertThat(next.at("/items").size()).isEqualTo(1);
		assertThat(next.at("/items/0/targetName").asString()).isEqualTo("폴더1");
		assertThat(next.at("/hasNext").asBoolean()).isFalse();
	}

	@Test
	void 나간_사람의_기록도_지금_닉네임과_함께_나온다() throws Exception {
		renameFolder(chulsoo, createFolder("맛집"), "카페");
		jdbc.update("UPDATE room_members SET status = 'LEFT' WHERE user_id = ?", chulsoo);
		jdbc.update("UPDATE users SET nickname = '철이' WHERE id = ?", chulsoo);

		assertThat(changes(younghee).at("/items/0/nickname").asString()).isEqualTo("철이");
		assertThat(changes(younghee).at("/items/0/memberId").asLong()).isEqualTo(memberId(chulsoo));
	}

	@Test
	void 닉네임이_같아도_일행_번호로_구분된다() throws Exception {
		jdbc.update("UPDATE users SET nickname = '영희' WHERE id = ?", chulsoo);
		long folder = createFolder("맛집");
		renameFolder(chulsoo, folder, "카페");

		JsonNode page = changes(younghee);

		assertThat(page.at("/items/0/memberId").asLong()).isEqualTo(memberId(chulsoo));
		assertThat(page.at("/items/1/memberId").asLong()).isEqualTo(memberId(younghee));
	}

	private long memberId(long userId) {
		return jdbc.queryForObject("SELECT id FROM room_members WHERE room_id = ? AND user_id = ?", Long.class, roomId,
				userId);
	}

	@Test
	void 저장이_취소되면_기록도_남지_않는다() throws Exception {
		transaction.executeWithoutResult(status -> {
			folderCommandUseCase.createFolder(roomId, younghee, "맛집");
			status.setRollbackOnly();
		});

		assertThat(changes(younghee).at("/items").size()).isZero();
	}

	/** X-13 */
	@Test
	void 일행이_아니면_볼_수_없고_잘못된_before는_막는다() throws Exception {
		String url = "/api/rooms/" + roomId + "/changes";
		api.get(jisu, url).fails(404, "NOT_FOUND");
		api.get(younghee, url + "?before=abc").fails(400, "INVALID_INPUT");
		api.send(get(url)).fails(401, "AUTH_REQUIRED");
	}

	private JsonNode changes(long userId) throws Exception {
		return api.get(userId, "/api/rooms/" + roomId + "/changes").data("");
	}

	/** 고친 기록만. 최근 것부터. */
	private JsonNode updates() throws Exception {
		var found = json.createArrayNode();
		changes(younghee).at("/items").forEach(item -> {
			if (item.at("/action").asString().equals("UPDATE")) {
				found.add(item);
			}
		});
		return found;
	}

	private void assertLine(JsonNode line, String nickname, String action, String targetType, long targetId,
			String targetName, String field, String oldValue, String newValue) {
		assertThat(line.at("/nickname").asString()).isEqualTo(nickname);
		assertThat(line.at("/action").asString()).isEqualTo(action);
		assertThat(line.at("/targetType").asString()).isEqualTo(targetType);
		assertThat(line.at("/targetId").asLong()).isEqualTo(targetId);
		assertThat(line.at("/targetName").asString()).isEqualTo(targetName);
		assertText(line, "/field", field);
		assertText(line, "/oldValue", oldValue);
		assertText(line, "/newValue", newValue);
	}

	private void assertText(JsonNode line, String path, String expected) {
		JsonNode value = line.at(path);
		assertThat(value.isNull() ? null : value.asString()).as(path + " " + line).isEqualTo(expected);
	}

	private long createFolder(String name) throws Exception {
		return api.post(younghee, "/api/rooms/" + roomId + "/folders", "{\"name\": \"" + name + "\"}").data("/id")
				.asLong();
	}

	private void renameFolder(long userId, long folderId, String name) throws Exception {
		api.patch(userId, "/api/rooms/" + roomId + "/folders/" + folderId, "{\"name\": \"" + name + "\"}")
				.data("/version");
	}

	private long pin(String name) throws Exception {
		return api.post(younghee, "/api/rooms/" + roomId + "/places", """
				{"type": "PIN", "name": "%s", "latitude": 35.1, "longitude": 129.1}""".formatted(name))
				.data("/id").asLong();
	}

	private long addItem(long placeId, String day) throws Exception {
		return api.post(younghee, "/api/rooms/" + roomId + "/plan-items",
				"{\"placeId\": " + placeId + ", \"dayNumber\": " + day + "}").data("/id").asLong();
	}

	private void move(long itemId, String day, String beforeItemId) throws Exception {
		api.put(younghee, itemUrl(itemId) + "/position",
				"{\"dayNumber\": " + day + ", \"beforeItemId\": " + beforeItemId + "}").data("/version");
	}

	private void edit(long userId, long itemId, String body) throws Exception {
		api.patch(userId, itemUrl(itemId), body).data("/version");
	}

	private String itemUrl(long itemId) {
		return "/api/rooms/" + roomId + "/plan-items/" + itemId;
	}
}
