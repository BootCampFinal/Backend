package com.mijeong.room.domain.event;

/** 회의실의 내용이 바뀌어 버전이 올랐다 (E-19). 받는 쪽은 커밋된 뒤에 처리한다. */
public record RoomVersionRaisedEvent(long roomId, long version) {
}
