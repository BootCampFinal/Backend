package com.mijeong.global.security;

import com.mijeong.global.error.ErrorCode;
import com.mijeong.global.response.ApiResponse;
import com.mijeong.global.response.ErrorBody;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Controller에 닿기 전에 막힌 요청(로그인 안 함, CSRF, WebSocket 연결)에도 같은 모양의 오류를 돌려준다. */
@Component
@RequiredArgsConstructor
public class SecurityErrorWriter {

	private final JsonMapper jsonMapper;

	public void write(HttpServletResponse response, ErrorCode code) throws IOException {
		response.setStatus(code.getStatus());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.getWriter().write(jsonMapper.writeValueAsString(ApiResponse.fail(ErrorBody.of(code))));
	}
}
