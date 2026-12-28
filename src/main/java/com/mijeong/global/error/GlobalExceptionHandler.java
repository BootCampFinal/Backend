package com.mijeong.global.error;

import com.mijeong.global.response.ApiResponse;
import com.mijeong.global.response.ErrorBody;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** 오류를 공통 응답으로 바꾸는 한 곳. 로그인과 CSRF 오류는 필터에서 나서 SecurityErrorWriter가 맡는다. */
@Slf4j
@RestControllerAdvice
class GlobalExceptionHandler {

	@ExceptionHandler
	ResponseEntity<ApiResponse<Void>> handle(BusinessException e) {
		return respond(ErrorBody.of(e));
	}

	@ExceptionHandler
	ResponseEntity<ApiResponse<Void>> handle(MethodArgumentNotValidException e) {
		List<FieldError> fieldErrors = e.getFieldErrors().stream()
				.map(f -> new FieldError(f.getField(), String.valueOf(f.getDefaultMessage())))
				.toList();
		return respond(ErrorBody.of(ErrorCode.INVALID_INPUT, fieldErrors));
	}

	/** 잘못된 JSON, 숫자 자리에 온 글자. 받은 값은 개인정보일 수 있어 로그에 남기지 않는다. */
	@ExceptionHandler({ HttpMessageNotReadableException.class, TypeMismatchException.class })
	ResponseEntity<ApiResponse<Void>> handleMalformed(Exception e) {
		return respond(ErrorBody.of(ErrorCode.INVALID_INPUT));
	}

	@ExceptionHandler
	ResponseEntity<ApiResponse<Void>> handle(Exception e) {
		// 없는 주소, 틀린 메서드처럼 Spring이 4xx로 정해 둔 오류
		if (e instanceof ErrorResponse spring && spring.getStatusCode().is4xxClientError()) {
			boolean notFound = spring.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND);
			return respond(ErrorBody.of(notFound ? ErrorCode.NOT_FOUND : ErrorCode.INVALID_INPUT));
		}
		log.error("처리하지 못한 오류", e);
		return respond(ErrorBody.of(ErrorCode.INTERNAL_ERROR));
	}

	private static ResponseEntity<ApiResponse<Void>> respond(ErrorBody error) {
		return ResponseEntity.status(error.code().getStatus()).body(ApiResponse.fail(error));
	}
}
