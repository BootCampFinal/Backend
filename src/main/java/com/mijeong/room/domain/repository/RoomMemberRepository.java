package com.mijeong.room.domain.repository;

import com.mijeong.room.domain.model.RoomMember;
import java.util.List;
import java.util.Optional;

/** 조회는 모두 참여 중인 일행만 돌려준다. */
public interface RoomMemberRepository {

	void add(RoomMember member);

	/** 전에 나갔거나 내보내진 사람이면 있던 줄을 다시 쓴다. */
	void join(RoomMember member);

	int count(long roomId);

	Optional<RoomMember> find(long roomId, long userId);

	/** 들어온 순서. */
	List<RoomMember> findAllByRoomId(long roomId);

	List<RoomMember> findAllByUserId(long userId);
}
