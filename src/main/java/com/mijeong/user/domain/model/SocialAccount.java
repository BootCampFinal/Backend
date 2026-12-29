package com.mijeong.user.domain.model;

/** 카카오, 구글 계정. 서비스와 회원 번호를 묶어 한 이용자를 가리킨다. */
public record SocialAccount(SocialProvider provider, String providerUserId) {
}
