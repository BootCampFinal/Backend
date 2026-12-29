package com.mijeong.realtime.infrastructure.websocket;

import com.mijeong.realtime.application.command.EnterRoomCommand;
import com.mijeong.realtime.application.usecase.PresenceCommandUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;

/**
 * 연결이 열리고 닫힌 것을 알린다. 화면이 보낸 글은 읽지 않는다.
 *
 * <p>한계: 로그아웃하거나 로그인이 끝나도 열려 있던 연결은 서버가 끊지 않는다. 화면이 닫는다 (08 API-43).
 */
@Component
@RequiredArgsConstructor
class RoomSocketHandler extends AbstractWebSocketHandler {

	private final PresenceCommandUseCase presenceCommandUseCase;
	private final SocketConnections connections;

	@Override
	public void afterConnectionEstablished(WebSocketSession session) {
		connections.add(session);
		SocketUser user = SocketUser.of(session.getAttributes());
		// 여기서 오류가 나면 Spring이 연결을 닫고 아래 afterConnectionClosed를 부른다
		presenceCommandUseCase
				.enter(new EnterRoomCommand(user.roomId(), user.userId(), user.memberId(), session.getId()));
	}

	@Override
	protected void handlePongMessage(WebSocketSession session, PongMessage message) {
		connections.onPong(session.getId());
	}

	@Override
	public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
		connections.remove(session.getId());
		presenceCommandUseCase.leave(SocketUser.of(session.getAttributes()).roomId(), session.getId());
	}
}
