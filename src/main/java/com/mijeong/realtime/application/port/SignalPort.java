package com.mijeong.realtime.application.port;

import java.util.Collection;

public interface SignalPort {

	/** 보낼 신호를 맡기고 바로 돌아온다. 다 보낼 때까지 기다리지 않는다. */
	void send(Collection<String> connectionIds, RoomSignal signal);

	/** 연결을 끊게 맡기고 바로 돌아온다. */
	void disconnect(Collection<String> connectionIds);
}
