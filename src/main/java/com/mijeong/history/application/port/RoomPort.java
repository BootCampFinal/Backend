package com.mijeong.history.application.port;

import java.util.Map;

public interface RoomPort {

	/** 일행이 아니면 NOT_FOUND를 던진다. */
	void requireMember(long roomId, long userId);

	/** 회원 번호별 일행 번호. 나가거나 내보낸 사람도 있다. */
	Map<Long, Long> getMemberIds(long roomId);
}
