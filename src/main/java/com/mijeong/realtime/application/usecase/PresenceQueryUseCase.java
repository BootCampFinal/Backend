package com.mijeong.realtime.application.usecase;

import java.util.List;

public interface PresenceQueryUseCase {

	/** 지금 접속한 사람의 일행 번호. 일행인지는 부르는 쪽이 먼저 확인한다. */
	List<Long> getOnlineMemberIds(long roomId);
}
