package com.mijeong.room.domain.repository;

import com.mijeong.room.domain.model.RoomMember;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 조회는 모두 참여 중인 일행만 돌려준다. */
public interface RoomMemberRepository {

	void add(RoomMember member);

	/** 전에 나갔거나 내보내진 사람이면 있던 줄을 다시 쓴다. */
	void join(RoomMember member);

	int count(long roomId);

	/** 회의실마다 지금의 인원. */
	Map<Long, Integer> countByRoomIds(Collection<Long> roomIds);

	Optional<RoomMember> find(long roomId, long userId);

	/** 다른 회의실의 일행은 없는 것과 같다. */
	Optional<RoomMember> findById(long roomId, long memberId);

	/** 권한만 저장한다. */
	void updateRole(RoomMember member);

	/** 내보낸다. 담은 일정에 닉네임이 남도록 줄은 지우지 않는다. */
	void remove(RoomMember member, Instant now);

	/** 스스로 나간다. 내보낼 때처럼 줄은 지우지 않는다. */
	void leave(RoomMember member, Instant now);

	/** 나갔거나 내보내진 사람까지 모두. */
	List<RoomMember> findAllIncludingEnded(long roomId);

	/** 들어온 순서. */
	List<RoomMember> findAllByRoomId(long roomId);

	List<RoomMember> findAllByUserId(long userId);
}
