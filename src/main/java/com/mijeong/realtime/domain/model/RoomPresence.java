package com.mijeong.realtime.domain.model;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** 회의실 하나에 지금 연결된 화면들. 한 사람이 창을 여러 개 열 수 있다. */
public class RoomPresence {

	private final Map<String, Long> memberIds = new HashMap<>();
	private long version;
	private List<Long> announcedMemberIds = List.of();

	public void enter(String connectionId, long memberId) {
		memberIds.put(connectionId, memberId);
	}

	public void leave(String connectionId) {
		memberIds.remove(connectionId);
	}

	/** 이 일행의 연결을 모두 빼고, 뺀 연결을 돌려준다. */
	public Set<String> leaveAll(long memberId) {
		Set<String> left = memberIds.entrySet().stream().filter(entry -> entry.getValue() == memberId)
				.map(Map.Entry::getKey).collect(Collectors.toSet());
		left.forEach(memberIds::remove);
		return left;
	}

	/** 모두에게 마지막으로 알린 뒤 접속한 사람이 바뀌었는가. 같은 사람의 창만 늘거나 줄면 바뀐 것이 아니다 (T-80). */
	public boolean hasUnannouncedChange() {
		return !onlineMemberIds().equals(announcedMemberIds);
	}

	public void markAnnounced() {
		announcedMemberIds = onlineMemberIds();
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
