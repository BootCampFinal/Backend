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
class FolderApiTest {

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
	private long defaultFolderId;
	private long folderId;

	@BeforeEach
	void 폴더가_있는_회의실을_만든다() throws Exception {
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
		defaultFolderId = state().at("/folders/0/id").asLong();
		folderId = createFolder(younghee, roomId);
	}

	@AfterEach
	void 만든_것을_지운다() {
		data.clear();
	}

	@Test
	void t35_후보지_3개가_든_폴더를_지우면_후보지도_사라지고_담긴_날에서도_빠진다() throws Exception {
		long first = addPlace(folderId).data("/id").asLong();
		long second = addPlace(folderId).data("/id").asLong();
		long third = addPlace(folderId).data("/id").asLong();
		long stays = addPlace(null).data("/id").asLong();
		addPlanItem(first, 1);
		addPlanItem(stays, 1);
		addPlanItem(second, 3);
		addPlanItem(third, null);
		long version = state().at("/version").asLong();

		Result deleted = deleteFolder(chulsoo, folderId);
		long undoId = deleted.data("/undoId").asLong();

		JsonNode after = state();
		assertThat(deleted.data("/version").asLong()).isEqualTo(version + 1).isEqualTo(after.at("/version").asLong());
		assertThat(after.at("/folders").valueStream().map(folder -> folder.at("/id").asLong()))
				.containsExactly(defaultFolderId);
		assertThat(after.at("/places").valueStream().map(place -> place.at("/id").asLong())).containsExactly(stays);
		assertThat(after.at("/planItems").valueStream().map(item -> item.at("/placeId").asLong()))
				.containsExactly(stays);
		assertThat(after.at("/planItems/0/position").asInt()).isZero();
		assertThat(jdbc.queryForList("SELECT id FROM places WHERE deletion_id = ? ORDER BY id", Long.class, undoId))
				.containsExactly(first, second, third);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM plan_items WHERE deletion_id = ?", Integer.class, undoId))
				.isEqualTo(3);
		assertThat(jdbc.queryForMap("SELECT user_id, target_type, target_id FROM deletions WHERE id = ?", undoId))
				.containsEntry("user_id", chulsoo).containsEntry("target_type", "FOLDER")
				.containsEntry("target_id", folderId);
		assertThat(jdbc.queryForObject("SELECT deletion_id FROM folders WHERE id = ?", Long.class, folderId))
				.isEqualTo(undoId);
	}

	@Test
	void 먼저_지운_후보지는_폴더_삭제_기록에_묶이지_않는다() throws Exception {
		long hidden = addPlace(folderId).data("/id").asLong();
		long placeUndoId = api.delete(younghee, "/api/rooms/" + roomId + "/places/" + hidden).data("/undoId").asLong();

		deleteFolder(younghee, folderId).data("");

		assertThat(jdbc.queryForObject("SELECT deletion_id FROM places WHERE id = ?", Long.class, hidden))
				.isEqualTo(placeUndoId);
	}

	@Test
	void 폴더를_지우는_동안_다른_사람이_든_곳을_담아도_일정에_남지_않는다() throws Exception {
		long place = addPlace(folderId).data("/id").asLong();
		List<Callable<Integer>> requests = List.of(() -> deleteFolder(younghee, folderId).status(),
				() -> api.post(chulsoo, "/api/rooms/" + roomId + "/plan-items",
						"{\"placeId\": %d, \"dayNumber\": 1}".formatted(place)).status());

		List<Integer> statuses = new ArrayList<>();
		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			for (Future<Integer> status : pool.invokeAll(requests)) {
				statuses.add(status.get());
			}
		}

		assertThat(statuses.get(0)).isEqualTo(200);
		assertThat(statuses.get(1)).isIn(200, 404);
		assertThat(state().at("/planItems").size()).isZero();
	}

	@Test
	void t36_기본_폴더를_지우면_409이고_아무것도_바뀌지_않는다() throws Exception {
		JsonNode before = state();

		deleteFolder(younghee, defaultFolderId).fails(409, "CONFLICT");

		assertThat(state()).isEqualTo(before);
		assertThat(deletionCount()).isZero();
	}

	@Test
	void 지운_폴더에는_담을_수_없고_이름_바꾸기와_다시_지우기는_404다() throws Exception {
		deleteFolder(younghee, folderId).data("");
		long version = state().at("/version").asLong();

		addPlace(folderId).fails(404, "NOT_FOUND");
		api.patch(younghee, url(roomId, folderId), "{\"name\": \"맛집\"}").fails(404, "NOT_FOUND");
		deleteFolder(younghee, folderId).fails(404, "NOT_FOUND");

		assertThat(state().at("/version").asLong()).isEqualTo(version);
		assertThat(state().at("/places").size()).isZero();
		assertThat(deletionCount()).isEqualTo(1);
	}

	@Test
	void 폴더_지우기는_뷰어가_403이고_남과_다른_회의실의_폴더는_404다() throws Exception {
		long jisuFolderId = createFolder(jisu, jisuRoomId);
		long version = state().at("/version").asLong();

		deleteFolder(minsu, folderId).fails(403, "FORBIDDEN");
		deleteFolder(jisu, folderId).fails(404, "NOT_FOUND");
		deleteFolder(younghee, jisuFolderId).fails(404, "NOT_FOUND");

		assertThat(state().at("/version").asLong()).isEqualTo(version);
		assertThat(deletionCount()).isZero();
	}

	@Test
	void 두_사람이_동시에_같은_폴더를_지우면_한_번만_지워진다() throws Exception {
		addPlace(folderId).data("");
		List<Callable<Integer>> requests = List.of(() -> deleteFolder(younghee, folderId).status(),
				() -> deleteFolder(chulsoo, folderId).status());

		List<Integer> statuses = new ArrayList<>();
		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			for (Future<Integer> status : pool.invokeAll(requests)) {
				statuses.add(status.get());
			}
		}

		assertThat(statuses).containsExactlyInAnyOrder(200, 404);
		assertThat(deletionCount()).isEqualTo(1);
	}

	@Test
	void 같은_이름의_폴더는_만들거나_바꿀_수_없고_지운_이름과_다른_회의실의_이름은_쓸_수_있다() throws Exception {
		long food = create("Food").data("/id").asLong();
		long version = state().at("/version").asLong();

		create(" 카페 ").fails(409, "CONFLICT");
		create("food").fails(409, "CONFLICT");
		create("기본").fails(409, "CONFLICT");
		rename(food, "카페").fails(409, "CONFLICT");

		assertThat(state().at("/version").asLong()).isEqualTo(version);
		rename(food, "food").data("/version");
		createFolder(jisu, jisuRoomId);
		deleteFolder(younghee, folderId).data("");
		rename(food, "카페").data("/version");
	}

	@Test
	void 이미_이름이_겹친_폴더도_자기_이름은_그대로_저장할_수_있다() throws Exception {
		create("맛집").data("/id");
		long later = create("야경").data("/id").asLong();
		jdbc.update("UPDATE folders SET name = '맛집' WHERE id = ?", later);

		rename(later, "맛집").data("/version");
	}

	@Test
	void 두_사람이_동시에_같은_이름을_만들면_하나만_만들어진다() throws Exception {
		List<Callable<Integer>> requests = List.of(() -> create("맛집").status(),
				() -> api.post(chulsoo, "/api/rooms/" + roomId + "/folders", "{\"name\": \"맛집\"}").status());

		List<Integer> statuses = new ArrayList<>();
		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			for (Future<Integer> status : pool.invokeAll(requests)) {
				statuses.add(status.get());
			}
		}

		assertThat(statuses).containsExactlyInAnyOrder(200, 409);
	}

	@Test
	void 지운_폴더를_되돌릴_때_같은_이름이_있으면_그_폴더에_합친다() throws Exception {
		long alone = addPlace(folderId).data("/id").asLong();
		long together = addPlace(folderId).data("/id").asLong();
		addPlanItem(together, 1);
		long placeUndoId = api.delete(younghee, "/api/rooms/" + roomId + "/places/" + alone).data("/undoId").asLong();
		long folderUndoId = deleteFolder(younghee, folderId).data("/undoId").asLong();
		long newFolderId = createFolder(chulsoo, roomId);

		undo(folderUndoId);
		undo(placeUndoId); // 폴더보다 먼저 따로 지운 것도 합친 폴더로 간다

		JsonNode after = state();
		assertThat(after.at("/folders").valueStream().map(folder -> folder.at("/id").asLong()))
				.containsExactly(defaultFolderId, newFolderId);
		assertThat(after.at("/places").valueStream().map(place -> place.at("/folderId").asLong()))
				.containsExactly(newFolderId, newFolderId);
		assertThat(after.at("/planItems").valueStream().map(item -> item.at("/placeId").asLong()))
				.containsExactly(together);
		assertThat(api.get(younghee, "/api/rooms/" + roomId + "/changes").data("/items/1/action").asString())
				.isEqualTo("UNDO");
	}

	private Result create(String name) throws Exception {
		return api.post(younghee, "/api/rooms/" + roomId + "/folders", "{\"name\": \"" + name + "\"}");
	}

	private Result rename(long folder, String name) throws Exception {
		return api.patch(younghee, url(roomId, folder), "{\"name\": \"" + name + "\"}");
	}

	private void undo(long undoId) throws Exception {
		api.post(younghee, "/api/rooms/" + roomId + "/undos/" + undoId, "").data("/version");
	}

	private long createRoom(long userId) throws Exception {
		return api.post(userId, "/api/rooms",
				"{\"name\": \"제주\", \"startDate\": \"2027-02-06\", \"endDate\": \"2027-02-08\"}").data("/id").asLong();
	}

	private long createFolder(long userId, long room) throws Exception {
		return api.post(userId, "/api/rooms/" + room + "/folders", "{\"name\": \"카페\"}").data("/id").asLong();
	}

	private Result addPlace(Long folder) throws Exception {
		String word = "곳" + UUID.randomUUID().toString().substring(0, 8);
		long publicPlaceId = data.publicPlace(word, word, "제주시 1", "ETC", true);
		return api.post(younghee, "/api/rooms/" + roomId + "/places",
				"{\"type\": \"PUBLIC\", \"publicPlaceId\": %d, \"folderId\": %d}".formatted(publicPlaceId, folder));
	}

	private void addPlanItem(long placeId, Integer day) throws Exception {
		api.post(younghee, "/api/rooms/" + roomId + "/plan-items",
				"{\"placeId\": %d, \"dayNumber\": %d}".formatted(placeId, day)).data("");
	}

	private Result deleteFolder(long userId, long folder) throws Exception {
		return api.delete(userId, url(roomId, folder));
	}

	private static String url(long room, long folder) {
		return "/api/rooms/" + room + "/folders/" + folder;
	}

	private JsonNode state() throws Exception {
		return api.get(younghee, "/api/rooms/" + roomId + "/state").data("");
	}

	private int deletionCount() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM deletions WHERE room_id = ?", Integer.class, roomId);
	}
}
