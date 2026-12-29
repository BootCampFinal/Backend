package com.mijeong.realtime.infrastructure.websocket;

import java.util.Map;

/** 연결하기 전에 확인한 사람. 확인한 곳에서 연결로 넘겨준다. */
record SocketUser(long roomId, long userId, long memberId) {

	private static final String KEY = SocketUser.class.getName();

	void putInto(Map<String, Object> attributes) {
		attributes.put(KEY, this);
	}

	static SocketUser of(Map<String, Object> attributes) {
		return (SocketUser) attributes.get(KEY);
	}
}
