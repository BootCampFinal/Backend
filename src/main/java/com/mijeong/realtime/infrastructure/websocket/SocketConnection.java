package com.mijeong.realtime.infrastructure.websocket;

import java.io.IOException;
import java.util.concurrent.Executor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;

/**
 * 연결 하나와 그 대기줄. 맡기는 쪽은 기다리지 않고, 보내는 일은 한 번에 하나씩 따로 한다. 화면은 가장 새 신호만 있으면
 * 되므로, 앞의 것을 보내는 동안 여러 개가 밀리면 마지막 것만 남긴다.
 */
@Slf4j
class SocketConnection {

	private final WebSocketSession session;
	private final Executor executor;

	private @Nullable TextMessage waitingSignal;
	private boolean pingWaiting;
	private boolean sending;
	private boolean answered = true;

	SocketConnection(WebSocketSession session, Executor executor) {
		this.session = session;
		this.executor = executor;
	}

	synchronized void send(TextMessage signal) {
		waitingSignal = signal;
		startSending();
	}

	/** 지난번 ping에 답이 없었으면 끊고, 있었으면 새 ping을 보낸다. */
	synchronized void checkAlive() {
		if (!answered) {
			// 닫는 일도 상대를 기다릴 수 있어 따로 한다
			executor.execute(() -> close(CloseStatus.SESSION_NOT_RELIABLE));
			return;
		}
		answered = false;
		pingWaiting = true;
		startSending();
	}

	/** 회의실을 떠난 사람의 연결을 끊는다. */
	void disconnect() {
		executor.execute(() -> close(CloseStatus.POLICY_VIOLATION));
	}

	synchronized void onPong() {
		answered = true;
	}

	private void startSending() {
		if (!sending) {
			sending = true;
			executor.execute(this::sendAll);
		}
	}

	private void sendAll() {
		try {
			for (WebSocketMessage<?> message = next(); message != null; message = next()) {
				session.sendMessage(message);
			}
		} catch (IOException | RuntimeException e) {
			// 끊긴 연결에서는 늘 있는 일이다. 화면이 다시 연결한다
			log.debug("신호를 보내지 못해 연결을 끊습니다", e);
			close(CloseStatus.SESSION_NOT_RELIABLE);
		}
	}

	private synchronized @Nullable WebSocketMessage<?> next() {
		if (waitingSignal != null) {
			TextMessage signal = waitingSignal;
			waitingSignal = null;
			return signal;
		}
		if (pingWaiting) {
			pingWaiting = false;
			return new PingMessage();
		}
		sending = false;
		return null;
	}

	private void close(CloseStatus status) {
		try {
			session.close(status);
		} catch (IOException | RuntimeException e) {
			log.debug("연결을 닫지 못했습니다", e);
		}
	}
}
