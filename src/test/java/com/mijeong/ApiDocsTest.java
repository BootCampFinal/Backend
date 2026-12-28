package com.mijeong;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

class ApiDocsTest {

	@Nested
	@SpringBootTest
	@AutoConfigureMockMvc
	// 내 PC에서 문서를 켜 둔 채 테스트하면 기본값을 볼 수 없어 건너뛴다. CI에서는 늘 실행된다
	@DisabledIfEnvironmentVariable(named = "SPRINGDOC_APIDOCS_ENABLED", matches = "(?i)true")
	class 기본_설정 {

		@Test
		void API_문서가_열리지_않는다(@Autowired MockMvc mvc) throws Exception {
			mvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
			mvc.perform(get("/v3/api-docs.yaml")).andExpect(status().isNotFound());
		}
	}

	@Nested
	@SpringBootTest(properties = "springdoc.api-docs.enabled=true")
	@AutoConfigureMockMvc
	@Import(SampleController.class)
	class 문서를_켰을_때 {

		@Test
		void 로그인하지_않아도_열리고_Controller가_나온다(@Autowired MockMvc mvc) throws Exception {
			mvc.perform(get("/v3/api-docs"))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.openapi").exists())
					.andExpect(jsonPath("$.paths['/api/sample'].get").exists());
		}

		@Test
		void 응답의_칸은_모두_필수이고_비울_수_있는_칸만_null을_허용한다(@Autowired MockMvc mvc) throws Exception {
			String schemas = "$.components.schemas";
			mvc.perform(get("/v3/api-docs"))
					.andExpect(jsonPath(schemas + ".UserView.required", containsInAnyOrder("id", "email", "nickname")))
					.andExpect(jsonPath(schemas + ".UserView.properties.email.type", containsInAnyOrder("string", "null")))
					.andExpect(jsonPath(schemas + ".UserView.properties.nickname.type").value("string"))
					.andExpect(jsonPath(schemas + ".ApiResponseUserView.required",
							containsInAnyOrder("success", "data", "error")))
					.andExpect(jsonPath(schemas + ".ApiResponseUserView.properties.error.anyOf[1].type").value("null"))
					.andExpect(jsonPath(schemas + ".ApiResponseUserView.properties.data.$ref").exists())
					.andExpect(jsonPath(schemas + ".ErrorBody.required",
							containsInAnyOrder("code", "message", "fieldErrors", "details")))
					// 로그인한 이용자 번호는 세션에서 얻으므로 요청 값으로 나오지 않는다
					.andExpect(jsonPath("$.paths['/api/me'].get.parameters").doesNotExist());
		}
	}

	@RestController
	static class SampleController {

		@GetMapping("/api/sample")
		String sample() {
			return "sample";
		}
	}
}
