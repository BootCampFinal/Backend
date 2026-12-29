package com.mijeong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 로그인한 이용자로 API를 부른다. */
public record TestApi(MockMvc mvc, JsonMapper json) {

	public Result get(long userId, String url, Object... variables) throws Exception {
		return send(MockMvcRequestBuilders.get(url, variables).with(loggedIn(userId)));
	}

	public Result post(long userId, String url, String body) throws Exception {
		return send(withBody(MockMvcRequestBuilders.post(url), body).with(loggedIn(userId)));
	}

	public Result patch(long userId, String url, String body) throws Exception {
		return send(withBody(MockMvcRequestBuilders.patch(url), body).with(loggedIn(userId)));
	}

	public Result put(long userId, String url, String body) throws Exception {
		return send(withBody(MockMvcRequestBuilders.put(url), body).with(loggedIn(userId)));
	}

	public Result delete(long userId, String url) throws Exception {
		return send(withBody(MockMvcRequestBuilders.delete(url), "").with(loggedIn(userId)));
	}

	public Result send(MockHttpServletRequestBuilder request) throws Exception {
		MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
		return new Result(response.getStatus(), json.readTree(response.getContentAsString(StandardCharsets.UTF_8)));
	}

	public static MockHttpServletRequestBuilder withBody(MockHttpServletRequestBuilder request, String body) {
		return request.with(csrfToken()).contentType(MediaType.APPLICATION_JSON).content(body);
	}

	/** 화면처럼 쿠키와 헤더에 같은 값을 넣는다. Spring의 csrf()는 다른 테스트와 함께 쓰는 서버의 CSRF 설정을 바꿔 놓아 쓰지 않는다. */
	private static RequestPostProcessor csrfToken() {
		return request -> {
			request.setCookies(new Cookie("XSRF-TOKEN", "test-token"));
			request.addHeader("X-XSRF-TOKEN", "test-token");
			return request;
		};
	}

	public static RequestPostProcessor loggedIn(long userId) {
		return authentication(UsernamePasswordAuthenticationToken.authenticated(userId, null, List.of()));
	}

	public record Result(int status, JsonNode body) {

		public JsonNode data(String path) {
			assertThat(status).as(body.toString()).isEqualTo(200);
			return body.at("/data" + path);
		}

		public void fails(int status, String code) {
			assertThat(this.status).as(body.toString()).isEqualTo(status);
			assertThat(body.at("/error/code").asString()).isEqualTo(code);
		}
	}
}
