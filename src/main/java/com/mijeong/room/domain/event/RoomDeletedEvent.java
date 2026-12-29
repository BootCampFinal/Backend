package com.mijeong.room.domain.event;

/** 회의실이 지워졌다 (E-07). 연결을 끊는 쪽은 커밋된 뒤에 처리한다. */
public record RoomDeletedEvent(long roomId) {
}
