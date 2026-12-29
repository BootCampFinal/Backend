package com.mijeong.realtime.infrastructure.websocket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

/** 받지 않고 멈춘 연결은 실제 네트워크로 만들기 어려워, 보내기가 멈춘 세션으로 확인한다. */
class SocketConnectionTest {

	private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
	private final WebSocketSession session = mock();
	private final SocketConnection connection = new SocketConnection(session, executor);

	@AfterEach
	void 끝낸다() {
		executor.shutdownNow();
	}

	@Test
	void 멈춘_연결에_맡겨도_기다리지_않고_풀리면_마지막_신호만_더_간다() throws Exception {
		CountDownLatch stuck = new CountDownLatch(1);
		BlockingQueue<Object> sent = new LinkedBlockingQueue<>();
		doAnswer(call -> {
			sent.add(((TextMessage) call.getArgument(0)).getPayload());
			stuck.await();
			return null;
		}).when(session).sendMessage(any());

		connection.send(new TextMessage("1"));
		assertThat(sent.poll(5, TimeUnit.SECONDS)).isEqualTo("1");
		// 보내기가 멈춰 있어도 여기를 지나간다. 기다리면 테스트가 끝나지 않는다
		for (String signal : List.of("2", "3", "4")) {
			connection.send(new TextMessage(signal));
		}
		assertThat(sent).isEmpty();

		stuck.countDown();
		assertThat(sent.poll(5, TimeUnit.SECONDS)).isEqualTo("4");
		assertThat(sent.poll(200, TimeUnit.MILLISECONDS)).isNull();
	}

	@Test
	void 보내다_실패하면_연결을_닫는다() throws Exception {
		doThrow(new IOException("끊김")).when(session).sendMessage(any());

		connection.send(new TextMessage("1"));

		verify(session, timeout(5000)).close(CloseStatus.SESSION_NOT_RELIABLE);
	}

	@Test
	void ping에_답하면_두고_답이_없으면_다음_번에_닫는다() throws Exception {
		connection.checkAlive();
		verify(session, timeout(5000)).sendMessage(any(PingMessage.class));
		connection.onPong();
		connection.checkAlive();
		verify(session, timeout(5000).times(2)).sendMessage(any(PingMessage.class));
		verify(session, never()).close(any());

		connection.checkAlive();
		verify(session, timeout(5000)).close(CloseStatus.SESSION_NOT_RELIABLE);
	}
}
