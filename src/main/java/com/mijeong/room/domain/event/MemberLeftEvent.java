package com.mijeong.room.domain.event;

/** 일행이 내보내졌다 (E-17). 받는 쪽은 커밋된 뒤에 처리한다. */
public record MemberLeftEvent(long roomId, long memberId) {
}
