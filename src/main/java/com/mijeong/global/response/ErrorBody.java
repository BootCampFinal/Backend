package com.mijeong.global.response;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.global.error.FieldError;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** fieldErrors는 INVALID_INPUT일 때만 채우고 그 밖에는 빈 배열이다. */
public record ErrorBody(ErrorCode code, String message, List<FieldError> fieldErrors, @Nullable Object details) {

	public static ErrorBody of(ErrorCode code) {
		return of(code, List.of());
	}

	public static ErrorBody of(ErrorCode code, List<FieldError> fieldErrors) {
		return new ErrorBody(code, code.getMessage(), fieldErrors, null);
	}

	public static ErrorBody of(BusinessException e) {
		return new ErrorBody(e.getErrorCode(), e.getMessage(), e.getFieldErrors(), null);
	}
}
