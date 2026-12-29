package com.mijeong.user.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;

import com.mijeong.RoomTestData;
import com.mijeong.TestApi;
import com.mijeong.TestApi.Result;
import com.mijeong.room.domain.repository.RoomRepository;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 영희가 만든 회의실 두 곳에 철수도 있다. 철수는 번호가 큰 회의실에 먼저 들어갔다. */
@SpringBootTest
@AutoConfigureMockMvc
class NicknameApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	JsonMapper json;
	@Autowired
	TransactionTemplate transaction;
	@MockitoSpyBean
	RoomRepository roomRepository;

	private TestApi api;
	private RoomTestData data;
	private long younghee;
	private long cheolsu;
	private long firstRoom;
	private long secondRoom;

	@BeforeEach
	void 회의실_두_곳을_만든다() throws Exception {
		api = new TestApi(mvc, json);
		data = new RoomTestData(jdbc);
		younghee = data.user("영희");
		cheolsu = data.user("철수");
		firstRoom = createRoom(younghee);
		secondRoom = createRoom(younghee);
		data.join(secondRoom, cheolsu, "VIEWER", "ACTIVE");
		data.join(firstRoom, cheolsu, "EDITOR", "ACTIVE");
	}

	@AfterEach
	void 만든_것을_지운다() {
		data.clear();
	}

	@Test
	void 바꾸면_참여_중인_모든_회의실에_새_닉네임이_나오고_버전이_오른다() throws Exception {
		Result changed = changeNickname(cheolsu, "  철수2 ");

		assertThat(changed.data("")).isEqualTo(api.get(cheolsu, "/api/me").data(""));
		assertThat(changed.data("/id").asLong()).isEqualTo(cheolsu);
		assertThat(changed.data("/nickname").asString()).isEqualTo("철수2");
		for (long room : List.of(firstRoom, secondRoom)) {
			JsonNode state = api.get(younghee, "/api/rooms/" + room + "/state").data("");
			assertThat(state.at("/version").asLong()).isEqualTo(2);
			assertThat(state.at("/members").valueStream().map(member -> member.at("/nickname").asString()))
					.containsExactly("영희", "철수2");
		}
	}

	@Test
	void 나갔거나_내보내졌거나_남의_회의실은_버전이_그대로다() throws Exception {
		long left = createRoom(younghee);
		long removed = createRoom(younghee);
		long others = createRoom(younghee);
		data.join(left, cheolsu, "EDITOR", "LEFT");
		data.join(removed, cheolsu, "EDITOR", "REMOVED");

		changeNickname(cheolsu, "철수2").data("");

		assertThat(List.of(version(left), version(removed), version(others))).containsOnly(1L);
		assertThat(List.of(version(firstRoom), version(secondRoom))).containsOnly(2L);
	}

	@ParameterizedTest
	@ValueSource(strings = { "철수", "가나다라마바사아자차", "😀😀" })
	void 닉네임_2자와_10자는_되고_지금과_같아도_된다(String nickname) throws Exception {
		assertThat(changeNickname(cheolsu, nickname).data("/nickname").asString()).isEqualTo(nickname);

		assertThat(nickname(cheolsu)).isEqualTo(nickname);
		assertThat(version(firstRoom)).isEqualTo(2);
	}

	@ParameterizedTest
	@ValueSource(strings = { "{\"nickname\": \"가\"}", "{\"nickname\": \"가나다라마바사아자차카\"}", "{\"nickname\": \" 가 \"}",
			"{\"nickname\": null}", "{}" })
	void 닉네임_1자와_11자는_400이고_아무것도_바뀌지_않는다(String body) throws Exception {
		Result result = api.patch(cheolsu, "/api/me", body);

		result.fails(400, "INVALID_INPUT");
		assertThat(result.body().at("/error/fieldErrors/0/field").asString()).isEqualTo("nickname");
		assertThat(nickname(cheolsu)).isEqualTo("철수");
		assertThat(version(firstRoom)).isOne();
	}

	@Test
	void t69_회의실_두_곳에_함께_있는_두_사람이_동시에_바꿔도_둘_다_된다() throws Exception {
		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			List<Future<Result>> waiting = transaction.execute(status -> {
				lock(firstRoom);
				List<Future<Result>> submitted = List.of(pool.submit(() -> changeNickname(younghee, "영희2")),
						pool.submit(() -> changeNickname(cheolsu, "철수2")));
				sleep(1000);
				assertThat(submitted).noneMatch(Future::isDone);
				// 둘 다 번호가 작은 회의실부터 기다리므로 큰 쪽은 아무도 잠그지 않았다
				lock(secondRoom);
				return submitted;
			});
			for (Future<Result> result : waiting) {
				result.get().data("");
			}
		}

		assertThat(List.of(version(firstRoom), version(secondRoom))).containsOnly(3L);
		assertThat(List.of(nickname(younghee), nickname(cheolsu))).containsExactly("영희2", "철수2");
	}

	@Test
	void 한_회의실의_버전을_올리지_못하면_아무것도_바뀌지_않는다() throws Exception {
		doThrow(new IllegalStateException("버전 실패")).when(roomRepository).raiseVersion(eq(secondRoom), any());

		assertThat(changeNickname(cheolsu, "철수2").status()).isEqualTo(500);

		assertThat(nickname(cheolsu)).isEqualTo("철수");
		assertThat(version(firstRoom)).isOne();
	}

	@Test
	void 로그인하지_않았거나_이용자가_없으면_401이다() throws Exception {
		api.send(TestApi.withBody(MockMvcRequestBuilders.patch("/api/me"), "{\"nickname\": \"철수2\"}"))
				.fails(401, "AUTH_REQUIRED");
		changeNickname(Long.MAX_VALUE, "철수2").fails(401, "AUTH_REQUIRED");
	}

	private long createRoom(long owner) throws Exception {
		return api.post(owner, "/api/rooms", "{\"name\": \"제주\"}").data("/id").asLong();
	}

	private Result changeNickname(long userId, String nickname) throws Exception {
		return api.patch(userId, "/api/me", "{\"nickname\": \"%s\"}".formatted(nickname));
	}

	private long version(long roomId) {
		return jdbc.queryForObject("SELECT version FROM rooms WHERE id = ?", Long.class, roomId);
	}

	private String nickname(long userId) {
		return jdbc.queryForObject("SELECT nickname FROM users WHERE id = ?", String.class, userId);
	}

	/** 누가 이미 잠갔으면 기다리지 않고 실패한다. */
	private void lock(long roomId) {
		jdbc.queryForList("SELECT id FROM rooms WHERE id = ? FOR UPDATE NOWAIT", roomId);
	}

	private static void sleep(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}
}
