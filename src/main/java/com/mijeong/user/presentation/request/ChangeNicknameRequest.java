package com.mijeong.user.presentation.request;

import jakarta.validation.constraints.NotNull;

/** 길이는 domain의 User가 본다. */
public record ChangeNicknameRequest(@NotNull(message = "닉네임을 입력해 주세요.") String nickname) {
}
