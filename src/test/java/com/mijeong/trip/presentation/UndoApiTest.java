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
class UndoApiTest {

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
	void 폴더가_있는_3일짜리_회의실을_만든다() throws Exception {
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
		folderId = createFolder("카페");
	}

	@AfterEach
	void 만든_것을_지운다() {
		data.clear();
	}

	@Test
	void t48_지운_후보지를_되돌리면_있던_폴더와_날짜와_순서로_돌아온다() throws Exception {
		long other = addPlace(null);
		long place = addPlace(folderId);
		addItem(other, 1);
		addItem(place, 1);
		addItem(other, 1);
		addItem(place, 1);
		addItem(place, 2);
		addItem(other, 2);
		addItem(place, null);
		JsonNode before = state();

		long undoId = deletePlace(younghee, place);
		Result undone = undo(younghee, undoId);

		JsonNode after = state();
		assertThat(undone.data("/version").asLong()).isEqualTo(before.at("/version").asLong() + 2)
				.isEqualTo(after.at("/version").asLong());
		assertThat(after.at("/places")).isEqualTo(before.at("/places"));
		assertThat(after.at("/planItems")).isEqualTo(before.at("/planItems"));
		assertThat(jdbc.queryForObject("SELECT undone_at IS NOT NULL FROM deletions WHERE id = ?", Boolean.class,
				undoId)).isTrue();
	}

	@Test
	void t49_이미_되돌린_것을_또_되돌리면_409이고_아무것도_바뀌지_않는다() throws Exception {
		long place = addPlace(folderId);
		long undoId = deletePlace(younghee, place);
		undo(younghee, undoId).data("");
		JsonNode before = state();

		undo(younghee, undoId).fails(409, "CONFLICT");

		assertThat(state()).isEqualTo(before);
	}

	@Test
	void 남이_지운_것과_없는_것은_404이고_뷰어는_403이다() throws Exception {
		long undoId = deletePlace(chulsoo, addPlace(folderId));
		long version = version();

		undo(younghee, undoId).fails(404, "NOT_FOUND");
		undo(chulsoo, undoId + 1_000_000).fails(404, "NOT_FOUND");
		undo(minsu, undoId).fails(403, "FORBIDDEN");
		undo(jisu, undoId).fails(404, "NOT_FOUND");
		// 일행인 회의실의 주소에 다른 회의실의 삭제 번호를 넣은 경우
		api.post(jisu, "/api/rooms/" + jisuRoomId + "/undos/" + undoId, "").fails(404, "NOT_FOUND");

		assertThat(version()).isEqualTo(version);
		assertThat(state().at("/places").size()).isZero();
	}

	@Test
	void 일정에서_뺀_것을_되돌리면_있던_날의_순서로_돌아온다() throws Exception {
		long place = addPlace(folderId);
		addItem(place, 1);
		long middle = addItem(place, 1);
		addItem(place, 1);
		JsonNode before = state();

		long undoId = removeItem(younghee, middle);
		undo(younghee, undoId).data("");

		assertThat(state().at("/planItems")).isEqualTo(before.at("/planItems"));
	}

	@Test
	void 그사이_그날의_항목이_줄면_맨_끝에_놓고_순서를_다시_매긴다() throws Exception {
		long place = addPlace(folderId);
		long first = addItem(place, 1);
		long second = addItem(place, 1);
		long last = addItem(place, 1);
		long undoId = removeItem(younghee, last);
		removeItem(chulsoo, first);

		undo(younghee, undoId).data("");

		assertThat(day(1)).containsExactly(second, last);
		assertThat(positions(1)).containsExactly(0, 1);
	}

	@Test
	void 날짜가_줄었으면_날짜_미정_칸_끝에_놓는다() throws Exception {
		long place = addPlace(folderId);
		long undated = addItem(place, null);
		long kept = addItem(place, 1);
		long third = addItem(place, 3);
		long second = addItem(place, 2);
		long undoId = deletePlace(younghee, place);
		api.patch(younghee, "/api/rooms/" + roomId, "{\"startDate\": \"2027-02-06\", \"endDate\": \"2027-02-06\"}").data("");

		undo(younghee, undoId).data("");

		assertThat(day(1)).containsExactly(kept);
		assertThat(day(null)).containsExactly(undated, second, third);
		assertThat(positions(null)).containsExactly(0, 1, 2);
	}

	@Test
	void t64_뺀_일정의_후보지를_다른_사람이_지웠으면_되돌리지_않는다() throws Exception {
		long place = addPlace(folderId);
		long undoId = removeItem(younghee, addItem(place, 1));
		deletePlace(chulsoo, place);
		long version = version();

		undo(younghee, undoId).fails(409, "CONFLICT");

		assertThat(version()).isEqualTo(version);
		assertThat(state().at("/planItems").size()).isZero();
	}

	@Test
	void t65_지운_곳을_다시_담았으면_되돌리지_않는다() throws Exception {
		long publicPlaceId = publicPlace();
		long undoId = deletePlace(younghee, addPlace(publicPlaceId, folderId).data("/id").asLong());
		long again = addPlace(publicPlaceId, folderId).data("/id").asLong();
		long version = version();

		undo(younghee, undoId).fails(409, "CONFLICT");

		assertThat(version()).isEqualTo(version);
		assertThat(state().at("/places").valueStream().map(each -> each.at("/id").asLong())).containsExactly(again);
	}

	@Test
	void t63_지운_후보지의_태그를_지운_뒤_되돌리면_태그가_기타다() throws Exception {
		long tagId = api.post(younghee, "/api/rooms/" + roomId + "/tags", "{\"name\": \"야경\"}").data("/id").asLong();
		long place = addPlace(folderId);
		api.patch(younghee, "/api/rooms/" + roomId + "/places/" + place, "{\"tagId\": %d}".formatted(tagId)).data("");
		long undoId = deletePlace(younghee, place);
		api.delete(younghee, "/api/rooms/" + roomId + "/tags/" + tagId).data("");

		undo(younghee, undoId).data("");

		long etc = state().at("/tags").valueStream().filter(tag -> tag.at("/code").asString().equals("ETC"))
				.findFirst().orElseThrow().at("/id").asLong();
		assertThat(state().at("/places/0/tagId").asLong()).isEqualTo(etc);
	}

	@Test
	void t89_지운_폴더를_되돌리면_후보지와_일정이_있던_날과_순서로_돌아온다() throws Exception {
		long other = addPlace(null);
		long first = addPlace(folderId);
		long second = addPlace(folderId);
		addItem(first, 1);
		addItem(other, 1);
		addItem(second, 1);
		addItem(first, 2);
		addItem(second, null);
		JsonNode before = state();
		long undoId = deleteFolder(younghee, folderId);
		long version = version();

		Result undone = undo(younghee, undoId);

		JsonNode after = state();
		assertThat(undone.data("/version").asLong()).isEqualTo(version + 1);
		assertThat(after.at("/folders")).isEqualTo(before.at("/folders"));
		assertThat(after.at("/places")).isEqualTo(before.at("/places"));
		assertThat(after.at("/planItems")).isEqualTo(before.at("/planItems"));
	}

	@Test
	void t90_그사이_다시_담은_곳만_빼고_폴더를_되돌린다() throws Exception {
		long publicPlaceId = publicPlace();
		long old = addPlace(publicPlaceId, folderId).data("/id").asLong();
		long kept = addPlace(folderId);
		long other = addPlace(null);
		addItem(old, 1);
		long keptItem = addItem(kept, 1);
		long otherItem = addItem(other, 1);
		long undoId = deleteFolder(younghee, folderId);
		long again = addPlace(publicPlaceId, null).data("/id").asLong();

		undo(younghee, undoId).data("");

		assertThat(state().at("/places").valueStream().map(each -> each.at("/id").asLong()))
				.containsExactly(kept, other, again);
		assertThat(folderOf(kept)).isEqualTo(folderId);
		assertThat(folderOf(again)).isEqualTo(defaultFolderId);
		assertThat(day(1)).containsExactly(keptItem, otherItem);
		assertThat(positions(1)).containsExactly(0, 1);
	}

	@Test
	void 있던_폴더가_없어졌으면_기본_폴더로_되돌린다() throws Exception {
		long place = addPlace(folderId);
		long undoId = deletePlace(younghee, place);
		deleteFolder(chulsoo, folderId);

		undo(younghee, undoId).data("");

		assertThat(folderOf(place)).isEqualTo(defaultFolderId);
	}

	@Test
	void 두_번_눌러_동시에_되돌리면_한_번만_된다() throws Exception {
		long place = addPlace(folderId);
		addItem(place, 1);
		long undoId = deletePlace(younghee, place);
		long version = version();

		List<Integer> statuses = together(() -> undo(younghee, undoId).status(),
				() -> undo(younghee, undoId).status());

		assertThat(statuses).containsExactlyInAnyOrder(200, 409);
		assertThat(version()).isEqualTo(version + 1);
		assertThat(positions(1)).containsExactly(0);
	}

	@Test
	void 되돌리기와_다시_담기가_동시에_와도_같은_곳이_둘이_되지_않는다() throws Exception {
		long publicPlaceId = publicPlace();
		long undoId = deletePlace(younghee, addPlace(publicPlaceId, folderId).data("/id").asLong());

		List<Integer> statuses = together(() -> undo(younghee, undoId).status(),
				() -> addPlace(publicPlaceId, folderId).status());

		assertThat(statuses).containsExactlyInAnyOrder(200, 409);
		assertThat(state().at("/places").size()).isEqualTo(1);
	}

	@Test
	void 되돌리는_동안_다른_사람이_같은_날에_담아도_순서가_겹치지_않는다() throws Exception {
		long place = addPlace(folderId);
		long other = addPlace(folderId);
		addItem(place, 1);
		long undoId = deletePlace(younghee, place);

		List<Integer> statuses = together(() -> undo(younghee, undoId).status(),
				() -> addItemAs(chulsoo, other, 1).status());

		assertThat(statuses).containsExactly(200, 200);
		assertThat(positions(1)).containsExactly(0, 1);
	}

	@Test
	void 같은_날_일정을_지운_순서대로_되돌려도_순서가_그대로다() throws Exception {
		long place = api.post(younghee, "/api/rooms/" + roomId + "/places",
				"{\"type\": \"PIN\", \"name\": \"해운대\", \"latitude\": 35.1, \"longitude\": 129.1}").data("/id").asLong();
		List<Long> items = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			items.add(api.post(younghee, "/api/rooms/" + roomId + "/plan-items",
					"{\"placeId\": " + place + ", \"dayNumber\": 1}").data("/id").asLong());
		}
		// 앞의 것부터, 그리고 뒤의 것을 먼저 지우는 두 가지
		List<List<Integer>> threes = List.of(List.of(0, 1, 2), List.of(0, 2, 1), List.of(1, 0, 2), List.of(1, 2, 0),
				List.of(2, 0, 1), List.of(2, 1, 0));
		// 세 개를 지우는 순서와 되돌리는 순서의 모든 짝
		for (List<Integer> deleting : List.of(List.of(0, 1, 2), List.of(1, 0, 2), List.of(2, 0, 3), List.of(3, 1, 0))) {
			for (List<Integer> undoing : threes) {
				List<Long> undoIds = new ArrayList<>();
				for (int index : deleting) {
					undoIds.add(api.delete(younghee, "/api/rooms/" + roomId + "/plan-items/" + items.get(index))
							.data("/undoId").asLong());
				}
				for (int index : undoing) {
					undo(younghee, undoIds.get(index)).data("/version");
				}
				assertThat(day(1)).as("지운 순서 %s, 되돌린 순서 %s", deleting, undoing).containsExactlyElementsOf(items);
			}
		}
	}

	@Test
	void 두_사람이_각자_지운_일정을_어느_순서로_되돌려도_순서가_그대로다() throws Exception {
		long place = pin("해운대", defaultFolderId);
		List<Long> items = List.of(item(place), item(place), item(place));
		for (boolean youngheeFirst : List.of(true, false)) {
			long first = api.delete(younghee, "/api/rooms/" + roomId + "/plan-items/" + items.get(0)).data("/undoId").asLong();
			long second = api.delete(chulsoo, "/api/rooms/" + roomId + "/plan-items/" + items.get(1)).data("/undoId").asLong();
			if (youngheeFirst) {
				undo(younghee, first).data("/version");
			}
			undo(chulsoo, second).data("/version");
			if (!youngheeFirst) {
				undo(younghee, first).data("/version");
			}
			assertThat(day(1)).as("영희가 먼저 %s", youngheeFirst).containsExactlyElementsOf(items);
		}
	}

	@Test
	void 폴더를_지워_여러_일정이_함께_사라져도_지운_순서대로_되돌리면_순서가_그대로다() throws Exception {
		long inFolder = pin("해운대", folderId);
		long outside = pin("광안리", defaultFolderId);
		List<Long> items = List.of(item(inFolder), item(outside), item(inFolder), item(outside));
		long folder = api.delete(younghee, "/api/rooms/" + roomId + "/folders/" + folderId).data("/undoId").asLong();
		long single = api.delete(younghee, "/api/rooms/" + roomId + "/plan-items/" + items.get(1)).data("/undoId").asLong();

		undo(younghee, folder).data("/version");
		undo(younghee, single).data("/version");

		assertThat(day(1)).containsExactlyElementsOf(items);
	}

	private long pin(String name, long folder) throws Exception {
		return api.post(younghee, "/api/rooms/" + roomId + "/places",
				"{\"type\": \"PIN\", \"name\": \"%s\", \"latitude\": 35.1, \"longitude\": 129.1, \"folderId\": %d}"
						.formatted(name, folder)).data("/id").asLong();
	}

	private long item(long place) throws Exception {
		return api.post(younghee, "/api/rooms/" + roomId + "/plan-items",
				"{\"placeId\": " + place + ", \"dayNumber\": 1}").data("/id").asLong();
	}

	private static List<Integer> together(Callable<Integer> first, Callable<Integer> second) throws Exception {
		List<Integer> statuses = new ArrayList<>();
		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			for (Future<Integer> status : pool.invokeAll(List.of(first, second))) {
				statuses.add(status.get());
			}
		}
		return statuses;
	}

	private long createRoom(long userId) throws Exception {
		return api.post(userId, "/api/rooms",
				"{\"name\": \"제주\", \"startDate\": \"2027-02-06\", \"endDate\": \"2027-02-08\"}").data("/id").asLong();
	}

	private long createFolder(String name) throws Exception {
		return api.post(younghee, "/api/rooms/" + roomId + "/folders", "{\"name\": \"%s\"}".formatted(name))
				.data("/id").asLong();
	}

	private long publicPlace() {
		String word = "곳" + UUID.randomUUID().toString().substring(0, 8);
		return data.publicPlace(word, word, "제주시 1", "ETC", true);
	}

	private long addPlace(Long folder) throws Exception {
		return addPlace(publicPlace(), folder).data("/id").asLong();
	}

	private Result addPlace(long publicPlaceId, Long folder) throws Exception {
		return api.post(younghee, "/api/rooms/" + roomId + "/places",
				"{\"type\": \"PUBLIC\", \"publicPlaceId\": %d, \"folderId\": %d}".formatted(publicPlaceId, folder));
	}

	private void move(long place, long folder) throws Exception {
		api.patch(younghee, "/api/rooms/" + roomId + "/places/" + place, "{\"folderId\": %d}".formatted(folder))
				.data("");
	}

	private long addItem(long placeId, Integer day) throws Exception {
		return addItemAs(younghee, placeId, day).data("/id").asLong();
	}

	private Result addItemAs(long userId, long placeId, Integer day) throws Exception {
		return api.post(userId, "/api/rooms/" + roomId + "/plan-items",
				"{\"placeId\": %d, \"dayNumber\": %d}".formatted(placeId, day));
	}

	private long deletePlace(long userId, long place) throws Exception {
		return api.delete(userId, "/api/rooms/" + roomId + "/places/" + place).data("/undoId").asLong();
	}

	private long deleteFolder(long userId, long folder) throws Exception {
		return api.delete(userId, "/api/rooms/" + roomId + "/folders/" + folder).data("/undoId").asLong();
	}

	private long removeItem(long userId, long item) throws Exception {
		return api.delete(userId, "/api/rooms/" + roomId + "/plan-items/" + item).data("/undoId").asLong();
	}

	private Result undo(long userId, long undoId) throws Exception {
		return api.post(userId, "/api/rooms/" + roomId + "/undos/" + undoId, "");
	}

	private JsonNode state() throws Exception {
		return api.get(younghee, "/api/rooms/" + roomId + "/state").data("");
	}

	private long version() throws Exception {
		return state().at("/version").asLong();
	}

	private long folderOf(long place) throws Exception {
		return state().at("/places").valueStream().filter(each -> each.at("/id").asLong() == place).findFirst()
				.orElseThrow().at("/folderId").asLong();
	}

	private List<Long> day(Integer dayNumber) throws Exception {
		return itemsOf(dayNumber).stream().map(item -> item.at("/id").asLong()).toList();
	}

	private List<Integer> positions(Integer dayNumber) throws Exception {
		return itemsOf(dayNumber).stream().map(item -> item.at("/position").asInt()).toList();
	}

	private List<JsonNode> itemsOf(Integer dayNumber) throws Exception {
		return state().at("/planItems").valueStream().filter(item -> dayNumber == null ? item.at("/dayNumber").isNull()
				: item.at("/dayNumber").asInt(0) == dayNumber).toList();
	}
}
