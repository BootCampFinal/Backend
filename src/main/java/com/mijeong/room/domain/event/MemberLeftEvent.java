package com.mijeong.room.domain.event;

/** 일행이 내보내지거나 (E-17) 스스로 나갔다 (E-18). 받는 쪽은 커밋된 뒤에 처리한다. */
public record MemberLeftEvent(long roomId, long memberId) {
}
