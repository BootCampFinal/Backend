package com.mijeong.user.domain.event;

/** 닉네임이 바뀌었다 (E-03). 받는 쪽은 같은 트랜잭션에서 처리한다. */
public record NicknameChangedEvent(long userId) {
}
