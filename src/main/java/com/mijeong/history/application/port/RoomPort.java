package com.mijeong.history.application.port;

public interface RoomPort {

	/** 일행이 아니면 NOT_FOUND를 던진다. */
	void requireMember(long roomId, long userId);
}
