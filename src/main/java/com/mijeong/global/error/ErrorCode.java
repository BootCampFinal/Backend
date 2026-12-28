package com.mijeong.global.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 08 API 명세 0.3의 에러 코드. 화면은 message가 아니라 이 이름을 보고 동작을 정한다. */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

	AUTH_REQUIRED(401, "로그인이 필요합니다."),
	LOGIN_FAILED(401, "이메일 또는 비밀번호가 맞지 않습니다."),
	FORBIDDEN(403, "권한이 없습니다."),
	NOT_FOUND(404, "찾을 수 없습니다."),
	INVALID_INPUT(400, "입력값을 확인해 주세요."),
	INVITE_EXPIRED(410, "만료된 링크입니다."),
	ROOM_FULL(409, "인원이 가득 찼습니다."),
	CONFLICT(409, "지금은 할 수 없습니다."),
	INTERNAL_ERROR(500, "잠시 후 다시 시도해 주세요.");

	/** domain에서도 쓰므로 Spring의 HttpStatus 대신 숫자로 둔다. */
	private final int status;
	private final String message;
}
