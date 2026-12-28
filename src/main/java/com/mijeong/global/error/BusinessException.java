package com.mijeong.global.error;

import java.util.List;
import lombok.Getter;

/** 규칙에 어긋난 요청. GlobalExceptionHandler가 공통 오류 응답으로 바꾼다. */
@Getter
public class BusinessException extends RuntimeException {

	private final ErrorCode errorCode;
	private final transient List<FieldError> fieldErrors;

	public BusinessException(ErrorCode errorCode) {
		this(errorCode, errorCode.getMessage());
	}

	public BusinessException(ErrorCode errorCode, String message) {
		this(errorCode, message, List.of());
	}

	private BusinessException(ErrorCode errorCode, String message, List<FieldError> fieldErrors) {
		super(message);
		this.errorCode = errorCode;
		this.fieldErrors = List.copyOf(fieldErrors);
	}

	public static BusinessException invalidInput(List<FieldError> fieldErrors) {
		return new BusinessException(ErrorCode.INVALID_INPUT, ErrorCode.INVALID_INPUT.getMessage(), fieldErrors);
	}
}
