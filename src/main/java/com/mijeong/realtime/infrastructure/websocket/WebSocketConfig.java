package com.mijeong.realtime.infrastructure.websocket;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

// 장소 자료 넣기(import)처럼 웹 서버 없이 켤 때는 연결도, 연결을 살피는 일도 없다
@Configuration
@ConditionalOnWebApplication
@EnableWebSocket
@EnableScheduling
@RequiredArgsConstructor
class WebSocketConfig implements WebSocketConfigurer {

	private final RoomSocketHandler handler;
	private final RoomHandshakeInterceptor interceptor;

	/** API-43 */
	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		registry.addHandler(handler, "/api/rooms/{roomId}/ws")
				.addInterceptors(interceptor)
				// 사이트 주소는 일행인지 본 다음에 interceptor가 확인한다. Spring의 확인은 순서와 오류 모양이 다르다
				.setAllowedOriginPatterns("*");
	}
}
