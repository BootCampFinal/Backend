package com.mijeong.global.response;

import org.jspecify.annotations.Nullable;

/** 모든 API가 함께 쓰는 응답 모양 (08 API 명세 0.2). */
public record ApiResponse<T>(boolean success, T data, @Nullable ErrorBody error) {

	public static <T> ApiResponse<T> ok(T data) {
		return new ApiResponse<>(true, data, null);
	}

	/** 돌려줄 것이 없을 때. data가 null이다. */
	public static ApiResponse<Void> ok() {
		return new ApiResponse<>(true, null, null);
	}

	public static ApiResponse<Void> fail(ErrorBody error) {
		return new ApiResponse<>(false, null, error);
	}
}
