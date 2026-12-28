package com.mijeong.global.error;

import com.mijeong.global.response.ApiResponse;
import com.mijeong.global.response.ErrorBody;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** GlobalExceptionHandler까지 오지 못한 오류(필터에서 난 것, 이상한 주소)도 같은 모양으로 돌려준다. */
@Hidden
@RestController
class FallbackErrorController implements ErrorController {

	@RequestMapping("/error")
	ResponseEntity<ApiResponse<Void>> error(HttpServletRequest request) {
		ErrorCode code = codeOf(request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE));
		return ResponseEntity.status(code.getStatus()).body(ApiResponse.fail(ErrorBody.of(code)));
	}

	private static ErrorCode codeOf(Object status) {
		// 오류가 아니라 /error 주소를 직접 연 것
		if (status == null || status.equals(404)) {
			return ErrorCode.NOT_FOUND;
		}
		return (int) status < 500 ? ErrorCode.INVALID_INPUT : ErrorCode.INTERNAL_ERROR;
	}
}
