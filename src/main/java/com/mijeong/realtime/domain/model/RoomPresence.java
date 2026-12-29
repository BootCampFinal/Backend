package com.mijeong.realtime.domain.model;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 회의실 하나에 지금 연결된 화면들. 한 사람이 창을 여러 개 열 수 있다. */
public class RoomPresence {

	private final Map<String, Long> memberIds = new HashMap<>();
	private long version;

	/** @return 접속한 사람이 늘었으면 true. 이미 접속한 사람이 창을 하나 더 열면 false다 */
	public boolean enter(String connectionId, long memberId) {
		boolean joined = !memberIds.containsValue(memberId);
		memberIds.put(connectionId, memberId);
		return joined;
	}

	/** @return 접속한 사람이 줄었으면 true. 그 사람의 다른 창이 남아 있으면 false다 (T-80) */
	public boolean leave(String connectionId) {
		Long memberId = memberIds.remove(connectionId);
		return memberId != null && !memberIds.containsValue(memberId);
	}

	/** 커밋된 차례와 알려지는 차례가 다를 수 있어, 버전은 거꾸로 가지 않는다. */
	public void raiseVersion(long version) {
		this.version = Math.max(this.version, version);
	}

	public long version() {
		return version;
	}

	public List<Long> onlineMemberIds() {
		return memberIds.values().stream().distinct().sorted().toList();
	}

	public Set<String> connectionIds() {
		return Set.copyOf(memberIds.keySet());
	}
}
