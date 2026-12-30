package com.mijeong.room.domain.event;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * 회의실 정보의 한 칸을 고쳤다 (E-05, E-06, E-40). 값이 그대로여도 낸다. 받는 쪽은 같은 트랜잭션에서 처리한다.
 *
 * @param roomName 고친 뒤의 회의실 이름
 */
public record RoomContentChangedEvent(long roomId, long userId, String roomName, String field,
		@Nullable String oldValue, @Nullable String newValue, Instant changedAt) {
}
