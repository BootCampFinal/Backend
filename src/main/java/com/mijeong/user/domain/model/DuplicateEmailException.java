package com.mijeong.user.domain.model;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;

public class DuplicateEmailException extends BusinessException {

	public DuplicateEmailException() {
		super(ErrorCode.CONFLICT, "이미 가입한 이메일입니다.");
	}
}
