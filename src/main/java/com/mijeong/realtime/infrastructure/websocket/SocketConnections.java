package com.mijeong.realtime.infrastructure.websocket;

import com.mijeong.realtime.application.port.RoomSignal;
import com.mijeong.realtime.application.port.SignalPort;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.json.JsonMapper;

/** 지금 열려 있는 모든 연결. */
@Component
@RequiredArgsConstructor
class SocketConnections implements SignalPort {

	private final JsonMapper jsonMapper;

	/** 느린 연결이 다른 연결의 차례를 막지 않게 연결마다 따로 보낸다. */
	private final Executor executor = Executors.newVirtualThreadPerTaskExecutor();
	private final Map<String, SocketConnection> connections = new ConcurrentHashMap<>();

	void add(WebSocketSession session) {
		connections.put(session.getId(), new SocketConnection(session, executor));
	}

	void remove(String connectionId) {
		connections.remove(connectionId);
	}

	void onPong(String connectionId) {
		SocketConnection connection = connections.get(connectionId);
		if (connection != null) {
			connection.onPong();
		}
	}

	@Override
	public void send(Collection<String> connectionIds, RoomSignal signal) {
		TextMessage message = new TextMessage(jsonMapper.writeValueAsString(signal));
		for (String id : connectionIds) {
			SocketConnection connection = connections.get(id);
			if (connection != null) {
				connection.send(message);
			}
		}
	}

	@Override
	public void disconnect(Collection<String> connectionIds) {
		for (String id : connectionIds) {
			SocketConnection connection = connections.get(id);
			if (connection != null) {
				connection.disconnect();
			}
		}
	}

	/** 창을 닫았다는 소식 없이 끊긴 연결(인터넷 끊김, 노트북 덮음)을 찾아낸다. */
	@Scheduled(fixedRate = 30_000)
	void checkAlive() {
		connections.values().forEach(SocketConnection::checkAlive);
	}
}
