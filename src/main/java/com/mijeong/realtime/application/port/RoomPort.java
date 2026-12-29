package com.mijeong.realtime.application.port;

public interface RoomPort {

	/** 일행 번호를 돌려준다. 일행이 아니면 NOT_FOUND를 던진다. */
	long getMemberId(long roomId, long userId);

	/** 지금 버전. 일행이 아니면 NOT_FOUND를 던진다. */
	long getVersion(long roomId, long userId);
}
