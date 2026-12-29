package com.mijeong.realtime.application.usecase;

import com.mijeong.realtime.application.command.EnterRoomCommand;

public interface PresenceCommandUseCase {

	/** 연결해도 되는 사람인지 확인하고 일행 번호를 돌려준다. 일행이 아니면 NOT_FOUND를 던진다. */
	long authorize(long roomId, long userId);

	/** 접속한다 (E-37). 막 연결된 화면은 지금 버전을 받는다. */
	void enter(EnterRoomCommand command);

	/** 접속이 끊긴다 (E-38). 이미 끊긴 연결이면 아무 일도 하지 않는다. */
	void leave(long roomId, String connectionId);

	/** 회의실을 떠난 일행이 연 창을 모두 끊고 남은 사람에게 알린다 (P-16). */
	void disconnect(long roomId, long memberId);

	/** 지운 회의실의 모든 연결을 끊는다 (P-16). */
	void disconnectAll(long roomId);

	/** 회의실의 모든 연결에 새 버전을 알린다 (P-15). */
	void announceVersion(long roomId, long version);
}
