package com.mijeong.realtime.infrastructure.websocket;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;

import com.mijeong.RoomTestData;
import com.mijeong.TestApi;
import com.mijeong.realtime.application.port.RoomPort;
import com.mijeong.realtime.application.port.SignalPort;
import com.mijeong.room.application.usecase.RoomEditUseCase;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 실제 서버를 띄우고 WebSocket으로 연결한다. 영희가 만든 회의실에 철수가 뷰어로 있고, 지수는 일행이 아니다. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "mijeong.frontend-origins=" + RoomSocketTest.FRONTEND
		+ ",https://mijeong.example")
@AutoConfigureMockMvc
class RoomSocketTest {

	static final String FRONTEND = "http://localhost:3000";

	@LocalServerPort
	int port;
	@Autowired
	MockMvc mvc;
	@Autowired
	JsonMapper json;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	TransactionTemplate transaction;
	@Autowired
	RoomEditUseCase roomEditUseCase;
	@Autowired
	SessionRepository<? extends Session> sessions;
	@Autowired
	SocketConnections connections;
	@MockitoSpyBean
	RoomPort roomPort;
	@MockitoSpyBean
	SignalPort signalPort;

	private final HttpClient client = HttpClient.newHttpClient();
	private final List<Screen> screens = new ArrayList<>();
	private RoomTestData data;
	private TestApi api;
	private long younghee;
	private long chulsoo;
	private long jisu;
	private long roomId;

	@BeforeEach
	void 회의실을_만든다() throws Exception {
		data = new RoomTestData(jdbc);
		api = new TestApi(mvc, json);
		younghee = data.user("영희");
		chulsoo = data.user("철수");
		jisu = data.user("지수");
		roomId = createRoom(younghee);
		data.join(roomId, chulsoo, "VIEWER", "ACTIVE");
	}

	@AfterEach
	void 만든_것을_지운다() {
		screens.forEach(screen -> screen.socket.abort());
		client.close();
		for (long user : List.of(younghee, chulsoo, jisu)) {
			jdbc.update("DELETE FROM SPRING_SESSION WHERE PRINCIPAL_NAME = ?", String.valueOf(user));
		}
		data.clear();
	}

	@Test
	void t77_링크_권한을_바꾸면_같은_회의실의_연결에만_1초_안에_새_버전이_온다() throws Exception {
		long otherRoom = createRoom(jisu);
		Screen a = open(younghee, roomId);
		Screen b = open(chulsoo, roomId);
		Screen other = open(jisu, otherRoom);
		a.waitsFor(1, younghee, chulsoo);
		b.waitsFor(1, younghee, chulsoo);
		other.waitsFor(1, jisu);

		assertThat(changeLinkRole("EDITOR")).isEqualTo(2);

		a.waitsFor(2, younghee, chulsoo);
		b.waitsFor(2, younghee, chulsoo);
		other.hearsNothing();
	}

	@Test
	void 닉네임을_바꾸면_참여_중인_모든_회의실의_연결에_1초_안에_새_버전이_온다() throws Exception {
		long otherRoom = createRoom(jisu);
		data.join(otherRoom, chulsoo, "VIEWER", "ACTIVE");
		Screen a = open(younghee, roomId);
		Screen b = open(jisu, otherRoom);
		a.waitsFor(1, younghee);
		b.waitsFor(1, jisu);

		api.patch(chulsoo, "/api/me", "{\"nickname\": \"철수2\"}").data("");

		a.waitsFor(2, younghee);
		b.waitsFor(2, jisu);
	}

	@Test
	void 신호에는_버전과_접속자만_있다() throws Exception {
		JsonNode signal = open(younghee, roomId).next();

		assertThat(signal).isEqualTo(json.readTree(
				"{\"version\": 1, \"onlineMemberIds\": [%d]}".formatted(memberId(younghee))));
	}

	@Test
	void t78_되돌려진_저장은_알리지_않는다() throws Exception {
		Screen screen = open(younghee, roomId);
		screen.waitsFor(1, younghee);

		transaction.executeWithoutResult(status -> {
			roomEditUseCase.lockForEdit(roomId, younghee);
			roomEditUseCase.raiseVersion(roomId);
			status.setRollbackOnly();
		});

		screen.hearsNothing();
	}

	@Test
	void t79_끊긴_사이_바뀌면_다시_연결하자마자_지금_버전이_온다() throws Exception {
		Screen first = open(younghee, roomId);
		first.waitsFor(1, younghee);
		first.close();
		changeLinkRole("EDITOR");

		open(younghee, roomId).waitsFor(2, younghee);
	}

	@Test
	void t79_연결하는_도중에_바뀌어도_놓치지_않는다() throws Exception {
		// 옛 버전을 읽고 나서 알리기 전에 다른 사람이 저장한다
		doAnswer(call -> {
			Object old = call.callRealMethod();
			changeLinkRole("EDITOR");
			return old;
		}).when(roomPort).getVersion(anyLong(), anyLong());

		Screen screen = open(younghee, roomId);

		screen.waitsFor(2, younghee);
		screen.hearsNothingOlderThan(2);
	}

	@Test
	void t80_두_창_중_하나를_닫으면_남고_둘_다_닫으면_빠지며_남은_사람에게_알린다() throws Exception {
		Screen chulsooScreen = open(chulsoo, roomId);
		Screen first = open(younghee, roomId);
		Screen second = open(younghee, roomId);
		second.waitsFor(1, younghee, chulsoo);
		chulsooScreen.waitsFor(1, younghee, chulsoo);

		first.close();
		chulsooScreen.hearsNothing();
		assertThat(online(chulsoo)).containsExactlyInAnyOrder(memberId(younghee), memberId(chulsoo));

		second.close();
		chulsooScreen.waitsFor(1, chulsoo);
		assertThat(online(chulsoo)).containsExactly(memberId(chulsoo));
	}

	@Test
	void 두_창_중_먼저_연_창이_실패해도_접속한_것을_다른_사람에게_알린다() throws Exception {
		Screen chulsooScreen = open(chulsoo, roomId);
		chulsooScreen.waitsFor(1, chulsoo);
		// 첫 창이 버전을 읽는 사이 둘째 창이 연결되고, 첫 창은 DB 오류로 실패한다
		doAnswer(call -> {
			open(younghee, roomId).waitsFor(1, younghee, chulsoo);
			throw new IllegalStateException("DB 오류");
		}).doCallRealMethod().when(roomPort).getVersion(anyLong(), anyLong());

		open(younghee, roomId);

		chulsooScreen.waitsFor(1, younghee, chulsoo);
	}

	@Test
	void x16_내보내면_그_사람의_창만_모두_끊기고_다시_연결하면_404다() throws Exception {
		Screen owner = open(younghee, roomId);
		Screen first = open(chulsoo, roomId);
		Screen second = open(chulsoo, roomId);
		owner.waitsFor(1, younghee, chulsoo);
		second.waitsFor(1, younghee, chulsoo);

		removeChulsoo();

		assertThat(first.closed.get(1, SECONDS)).isEqualTo(1008);
		assertThat(second.closed.get(1, SECONDS)).isEqualTo(1008);
		owner.waitsFor(2, younghee);
		// 새 버전은 떠난 사람에게 가지 않는다
		second.hearsNothing();
		assertThat(online(younghee)).containsExactly(memberId(younghee));
		assertThat(owner.closed).isNotDone();
		assertRefused(chulsoo, roomId, FRONTEND, 404, "NOT_FOUND");
	}

	@Test
	void x16_스스로_나가면_그_사람의_창만_모두_끊기고_다시_연결하면_404다() throws Exception {
		Screen owner = open(younghee, roomId);
		Screen first = open(chulsoo, roomId);
		Screen second = open(chulsoo, roomId);
		owner.waitsFor(1, younghee, chulsoo);
		second.waitsFor(1, younghee, chulsoo);

		api.delete(chulsoo, "/api/rooms/" + roomId + "/members/me").data("");

		assertThat(first.closed.get(1, SECONDS)).isEqualTo(1008);
		assertThat(second.closed.get(1, SECONDS)).isEqualTo(1008);
		owner.waitsFor(2, younghee);
		second.hearsNothing();
		assertThat(owner.closed).isNotDone();
		assertRefused(chulsoo, roomId, FRONTEND, 404, "NOT_FOUND");
	}

	@Test
	void x16_연결하는_도중에_내보내도_연결이_남지_않는다() throws Exception {
		Screen owner = open(younghee, roomId);
		owner.waitsFor(1, younghee);
		// 아직 일행일 때 버전을 읽고, 알리기 전에 내보내진다
		doAnswer(call -> {
			Object old = call.callRealMethod();
			removeChulsoo();
			return old;
		}).when(roomPort).getVersion(anyLong(), anyLong());

		Screen screen = open(chulsoo, roomId);

		assertThat(screen.closed.get(1, SECONDS)).isEqualTo(1008);
		assertThat(screen.signals).isEmpty();
		owner.waitsFor(2, younghee);
		assertThat(online(younghee)).containsExactly(memberId(younghee));
	}

	@Test
	void x16_연결을_허락받은_직후에_내보내도_연결이_남지_않는다() throws Exception {
		// 목록에 오르기 전에 내보내져, 끊을 연결을 찾지 못한다
		doAnswer(call -> {
			Object memberId = call.callRealMethod();
			removeChulsoo();
			return memberId;
		}).when(roomPort).getMemberId(anyLong(), anyLong());

		Screen screen = open(chulsoo, roomId);

		assertThat(screen.closed.get(1, SECONDS)).isNotNull();
		assertThat(screen.signals).isEmpty();
		assertThat(online(younghee)).isEmpty();
	}

	@Test
	void 연결을_끊지_못해도_내보내기는_성공한다() throws Exception {
		open(chulsoo, roomId).waitsFor(1, chulsoo);
		doThrow(new IllegalStateException("끊기 실패")).when(signalPort).disconnect(ArgumentMatchers.any());

		removeChulsoo();

		assertThat(jdbc.queryForObject("SELECT status FROM room_members WHERE id = ?", String.class,
				memberId(chulsoo))).isEqualTo("REMOVED");
	}

	@Test
	void 회의실을_지우면_그_회의실의_창만_모두_끊기고_다시_연결하면_404다() throws Exception {
		long otherRoom = createRoom(jisu);
		Screen owner = open(younghee, roomId);
		Screen viewer = open(chulsoo, roomId);
		Screen other = open(jisu, otherRoom);
		viewer.waitsFor(1, younghee, chulsoo);
		other.waitsFor(1, jisu);

		deleteRoom();

		assertThat(owner.closed.get(1, SECONDS)).isEqualTo(1008);
		assertThat(viewer.closed.get(1, SECONDS)).isEqualTo(1008);
		assertThat(other.closed).isNotDone();
		assertRefused(chulsoo, roomId, FRONTEND, 404, "NOT_FOUND");
	}

	@Test
	void 연결하는_도중에_회의실을_지워도_연결이_남지_않는다() throws Exception {
		// 아직 있을 때 버전을 읽고, 알리기 전에 지워진다
		doAnswer(call -> {
			Object old = call.callRealMethod();
			deleteRoom();
			return old;
		}).when(roomPort).getVersion(anyLong(), anyLong());

		Screen screen = open(chulsoo, roomId);

		assertThat(screen.closed.get(1, SECONDS)).isEqualTo(1008);
		assertThat(screen.signals).isEmpty();
	}

	@Test
	void 연결을_끊지_못해도_회의실_지우기는_성공한다() throws Exception {
		open(chulsoo, roomId).waitsFor(1, chulsoo);
		doThrow(new IllegalStateException("끊기 실패")).when(signalPort).disconnect(ArgumentMatchers.any());

		deleteRoom();

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM rooms WHERE id = ?", Integer.class, roomId)).isZero();
	}

	@Test
	void t43_바뀐_것이_없어도_상태_조회에_접속자가_있다() throws Exception {
		open(chulsoo, roomId).waitsFor(1, chulsoo);

		JsonNode unchanged = api.get(younghee, "/api/rooms/" + roomId + "/state?since=1").data("");
		assertThat(unchanged.at("/changed").asBoolean()).isFalse();
		assertThat(unchanged.at("/onlineMemberIds")).isEqualTo(json.readTree("[" + memberId(chulsoo) + "]"));
		assertThat(online(younghee)).containsExactly(memberId(chulsoo));
	}

	@Test
	void x14_로그인하지_않으면_401_일행이_아니면_404다() throws Exception {
		data.join(roomId, jisu, "EDITOR", "REMOVED");

		assertRefused(null, roomId, FRONTEND, 401, "AUTH_REQUIRED");
		assertRefused(jisu, roomId, FRONTEND, 404, "NOT_FOUND");
		assertRefused(younghee, Long.MAX_VALUE, FRONTEND, 404, "NOT_FOUND");
		assertThat(online(younghee)).isEmpty();
	}

	@Test
	void x15_다른_사이트에서는_403이고_일행이_아니면_404가_먼저다() throws Exception {
		assertRefused(younghee, roomId, "https://evil.example", 403, "FORBIDDEN");
		assertRefused(younghee, roomId, "http://localhost:3000.evil.example", 403, "FORBIDDEN");
		assertRefused(younghee, roomId, "http://localhost:" + port, 403, "FORBIDDEN");
		assertRefused(younghee, roomId, null, 403, "FORBIDDEN");
		assertRefused(jisu, roomId, "https://evil.example", 404, "NOT_FOUND");
		assertThat(online(younghee)).isEmpty();

		connect(younghee, roomId, "https://mijeong.example").waitsFor(1, younghee);
	}

	@Test
	void 회의실_번호가_숫자가_아니면_400이다() throws Exception {
		assertThat(plainGet(younghee, "abc", FRONTEND).statusCode()).isEqualTo(400);
	}

	@Test
	void 두_사람이_동시에_저장해도_버전이_거꾸로_오지_않고_마지막_버전이_온다() throws Exception {
		jdbc.update("UPDATE room_members SET role = 'EDITOR' WHERE user_id = ?", chulsoo);
		Screen screen = open(younghee, roomId);
		screen.waitsFor(1, younghee);

		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			List<Future<?>> saves = new ArrayList<>();
			for (int i = 0; i < 20; i++) {
				long user = i % 2 == 0 ? younghee : chulsoo;
				saves.add(pool.submit(() -> transaction.executeWithoutResult(status -> {
					roomEditUseCase.lockForEdit(roomId, user);
					roomEditUseCase.raiseVersion(roomId);
				})));
			}
			for (Future<?> save : saves) {
				save.get();
			}
		}

		long last = 1;
		while (last < 21) {
			long version = screen.next().at("/version").asLong();
			assertThat(version).isGreaterThanOrEqualTo(last);
			last = version;
		}
		screen.hearsNothing();
	}

	@Test
	void 신호를_보내지_못해도_저장은_성공한다() throws Exception {
		open(younghee, roomId).waitsFor(1, younghee);
		doThrow(new IllegalStateException("신호 실패")).when(signalPort).send(ArgumentMatchers.any(),
				ArgumentMatchers.any());

		assertThat(changeLinkRole("EDITOR")).isEqualTo(2);
		assertThat(jdbc.queryForObject("SELECT version FROM rooms WHERE id = ?", Long.class, roomId)).isEqualTo(2);
	}

	@Test
	void ping에_답하지_않는_연결은_끊겨서_접속자에서_빠진다() throws Exception {
		Screen screen = open(younghee, roomId);
		screen.waitsFor(1, younghee);
		// 연결만 하고 아무것도 읽거나 답하지 않는다. 자바의 WebSocket은 ping에 저절로 답해서 쓸 수 없다
		try (Socket silent = new Socket("localhost", port)) {
			silent.getOutputStream().write("""
					GET /api/rooms/%d/ws HTTP/1.1\r
					Host: localhost:%d\r
					Connection: Upgrade\r
					Upgrade: websocket\r
					Sec-WebSocket-Version: 13\r
					Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r
					Origin: %s\r
					Cookie: %s\r
					\r
					""".formatted(roomId, port, FRONTEND, cookie(chulsoo)).getBytes(StandardCharsets.US_ASCII));
			screen.waitsFor(1, younghee, chulsoo);

			connections.checkAlive();
			// 답할 시간을 준다. 영희의 화면은 답하고 남는다
			Thread.sleep(500);
			connections.checkAlive();

			screen.waitsFor(1, younghee);
			assertThat(online(younghee)).containsExactly(memberId(younghee));
		}
	}

	private long createRoom(long owner) throws Exception {
		return api.post(owner, "/api/rooms", "{\"name\": \"제주\"}").data("/id").asLong();
	}

	private long changeLinkRole(String role) throws Exception {
		return api.patch(younghee, "/api/rooms/" + roomId + "/link-role", "{\"role\": \"" + role + "\"}")
				.data("/version").asLong();
	}

	private void deleteRoom() throws Exception {
		String name = jdbc.queryForObject("SELECT name FROM rooms WHERE id = ?", String.class, roomId);
		api.post(younghee, "/api/rooms/" + roomId + "/delete", "{\"name\": \"" + name + "\"}").data("");
	}

	private void removeChulsoo() throws Exception {
		api.delete(younghee, "/api/rooms/" + roomId + "/members/" + memberId(chulsoo)).data("");
	}

	private List<Long> online(long userId) throws Exception {
		List<Long> ids = new ArrayList<>();
		api.get(userId, "/api/rooms/" + roomId + "/state").data("/onlineMemberIds").forEach(id -> ids.add(id.asLong()));
		return ids;
	}

	private long memberId(long userId) {
		return jdbc.queryForObject("SELECT id FROM room_members WHERE user_id = ? ORDER BY id LIMIT 1", Long.class,
				userId);
	}

	private Screen open(long userId, long room) throws Exception {
		return connect(userId, room, FRONTEND);
	}

	private Screen connect(@Nullable Long userId, long room, @Nullable String origin) throws Exception {
		Screen screen = new Screen();
		WebSocket.Builder builder = client.newWebSocketBuilder();
		if (userId != null) {
			builder.header("Cookie", cookie(userId));
		}
		if (origin != null) {
			builder.header("Origin", origin);
		}
		screen.socket = builder.buildAsync(URI.create("ws://localhost:" + port + "/api/rooms/" + room + "/ws"), screen)
				.get(5, SECONDS);
		screens.add(screen);
		return screen;
	}

	private void assertRefused(@Nullable Long userId, long room, @Nullable String origin, int status, String code)
			throws Exception {
		assertThatThrownBy(() -> connect(userId, room, origin)).isInstanceOfSatisfying(ExecutionException.class,
				e -> assertThat(((WebSocketHandshakeException) e.getCause()).getResponse().statusCode())
						.isEqualTo(status));
		HttpResponse<String> response = plainGet(userId, String.valueOf(room), origin);
		assertThat(response.statusCode()).isEqualTo(status);
		assertThat(json.readTree(response.body()).at("/error/code").asString()).isEqualTo(code);
	}

	/** 자바의 WebSocket은 거절된 응답의 본문을 주지 않아, 본문은 보통 요청으로 본다. */
	private HttpResponse<String> plainGet(@Nullable Long userId, String room, @Nullable String origin) throws Exception {
		HttpRequest.Builder request = HttpRequest
				.newBuilder(URI.create("http://localhost:" + port + "/api/rooms/" + room + "/ws"));
		if (userId != null) {
			request.header("Cookie", cookie(userId));
		}
		if (origin != null) {
			request.header("Origin", origin);
		}
		return client.send(request.build(), BodyHandlers.ofString());
	}

	private String cookie(long userId) {
		return "SESSION=" + Base64.getEncoder().encodeToString(login(sessions, userId).getBytes(StandardCharsets.UTF_8));
	}

	private static <S extends Session> String login(SessionRepository<S> sessions, long userId) {
		S session = sessions.createSession();
		session.setAttribute("SPRING_SECURITY_CONTEXT",
				new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated(userId, null, List.of())));
		sessions.save(session);
		return session.getId();
	}

	/** 화면 하나. 받은 신호를 차례대로 쌓아 둔다. */
	private class Screen implements WebSocket.Listener {

		private final BlockingQueue<JsonNode> signals = new LinkedBlockingQueue<>();
		private final StringBuilder text = new StringBuilder();
		/** 서버가 끊은 까닭의 번호. */
		private final CompletableFuture<Integer> closed = new CompletableFuture<>();
		private WebSocket socket;

		@Override
		public @Nullable CompletionStage<?> onText(WebSocket webSocket, CharSequence part, boolean last) {
			text.append(part);
			if (last) {
				signals.add(json.readTree(text.toString()));
				text.setLength(0);
			}
			webSocket.request(1);
			return null;
		}

		@Override
		public @Nullable CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
			closed.complete(statusCode);
			return null;
		}

		/** 1초 안에 와야 한다 (F-SYNC-01). */
		JsonNode next() throws InterruptedException {
			JsonNode signal = signals.poll(1, SECONDS);
			assertThat(signal).as("1초 안에 온 신호").isNotNull();
			return signal;
		}

		/** 이 버전과 접속자가 담긴 신호가 올 때까지 앞의 신호를 넘긴다. */
		void waitsFor(long version, long... userIds) throws InterruptedException {
			List<Long> expected = new ArrayList<>();
			for (long userId : userIds) {
				expected.add(memberId(userId));
			}
			while (true) {
				JsonNode signal = next();
				List<Long> online = new ArrayList<>();
				signal.at("/onlineMemberIds").forEach(id -> online.add(id.asLong()));
				if (signal.at("/version").asLong() == version && online.size() == expected.size()
						&& online.containsAll(expected)) {
					return;
				}
			}
		}

		void hearsNothing() throws InterruptedException {
			assertThat(signals.poll(500, MILLISECONDS)).isNull();
		}

		void hearsNothingOlderThan(long version) throws InterruptedException {
			for (JsonNode s = signals.poll(500, MILLISECONDS); s != null; s = signals.poll(500, MILLISECONDS)) {
				assertThat(s.at("/version").asLong()).isGreaterThanOrEqualTo(version);
			}
		}

		void close() throws Exception {
			socket.sendClose(WebSocket.NORMAL_CLOSURE, "").get(5, SECONDS);
		}
	}
}
