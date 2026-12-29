package com.mijeong.realtime.infrastructure.websocket;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.global.security.SecurityErrorWriter;
import com.mijeong.realtime.application.usecase.PresenceCommandUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

/** 연결하기 전에 일행인지(404), 우리 화면에서 왔는지(403)를 차례로 확인한다. 로그인(401)은 SecurityConfig가 먼저 본다. */
@Component
class RoomHandshakeInterceptor implements HandshakeInterceptor {

	private final PresenceCommandUseCase presenceCommandUseCase;
	private final SecurityErrorWriter errorWriter;
	private final List<String> frontendOrigins;

	RoomHandshakeInterceptor(PresenceCommandUseCase presenceCommandUseCase, SecurityErrorWriter errorWriter,
			@Value("${mijeong.frontend-origins}") List<String> frontendOrigins) {
		this.presenceCommandUseCase = presenceCommandUseCase;
		this.errorWriter = errorWriter;
		this.frontendOrigins = frontendOrigins;
	}

	@Override
	public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
			Map<String, Object> attributes) throws IOException {
		try {
			authorize(request).putInto(attributes);
			return true;
		} catch (BusinessException e) {
			errorWriter.write(((ServletServerHttpResponse) response).getServletResponse(), e.getErrorCode());
			return false;
		}
	}

	private SocketUser authorize(ServerHttpRequest request) {
		long roomId = roomId(((ServletServerHttpRequest) request).getServletRequest());
		long userId = (Long) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
		long memberId = presenceCommandUseCase.authorize(roomId, userId);
		// 다른 사이트가 이용자의 쿠키로 연결하는 것을 막는다. 브라우저는 이 헤더를 늘 보낸다 (X-15)
		if (!frontendOrigins.contains(request.getHeaders().getOrigin())) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		return new SocketUser(roomId, userId, memberId);
	}

	private static long roomId(HttpServletRequest request) {
		Map<?, ?> variables = (Map<?, ?>) request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
		try {
			return Long.parseLong((String) variables.get("roomId"));
		} catch (NumberFormatException e) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
	}

	@Override
	public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
			@Nullable Exception exception) {
	}
}
