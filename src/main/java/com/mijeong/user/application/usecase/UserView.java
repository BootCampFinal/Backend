package com.mijeong.user.application.usecase;

import org.jspecify.annotations.Nullable;

/** 내 정보. 소셜 로그인만 쓰면 email이 null일 수 있다. */
public record UserView(long id, @Nullable String email, String nickname) {
}
