package com.mijeong.room.infrastructure.persistence;

import static com.mijeong.room.infrastructure.persistence.RoomMemberJpaEntity.ACTIVE;

import com.mijeong.room.domain.model.RoomMember;
import com.mijeong.room.domain.repository.RoomMemberRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class RoomMemberRepositoryAdapter implements RoomMemberRepository {

	private final SpringDataRoomMemberRepository members;

	@Override
	public void add(RoomMember member) {
		members.save(RoomMemberJpaEntity.from(member));
	}

	@Override
	public void join(RoomMember member) {
		members.findByRoomIdAndUserId(member.roomId(), member.userId())
				.ifPresentOrElse(ended -> ended.rejoin(member), () -> add(member));
	}

	@Override
	public int count(long roomId) {
		return members.countByRoomIdAndStatus(roomId, ACTIVE);
	}

	/** 한 회의실은 8명까지라 줄을 읽어서 센다. */
	@Override
	public Map<Long, Integer> countByRoomIds(Collection<Long> roomIds) {
		return members.findByRoomIdInAndStatus(roomIds, ACTIVE).stream().map(RoomMemberJpaEntity::toDomain)
				.collect(Collectors.toMap(RoomMember::roomId, member -> 1, Integer::sum));
	}

	@Override
	public Optional<RoomMember> find(long roomId, long userId) {
		return members.findByRoomIdAndUserIdAndStatus(roomId, userId, ACTIVE).map(RoomMemberJpaEntity::toDomain);
	}

	@Override
	public Optional<RoomMember> findById(long roomId, long memberId) {
		return members.findByIdAndRoomIdAndStatus(memberId, roomId, ACTIVE).map(RoomMemberJpaEntity::toDomain);
	}

	@Override
	public void updateRole(RoomMember member) {
		members.findById(member.id()).orElseThrow().changeRole(member);
	}

	@Override
	public void remove(RoomMember member, Instant now) {
		members.findById(member.id()).orElseThrow().remove(now);
	}

	@Override
	public void leave(RoomMember member, Instant now) {
		members.findById(member.id()).orElseThrow().leave(now);
	}

	@Override
	public List<RoomMember> findAllIncludingEnded(long roomId) {
		return members.findByRoomId(roomId).stream().map(RoomMemberJpaEntity::toDomain).toList();
	}

	@Override
	public List<RoomMember> findAllByRoomId(long roomId) {
		return members.findByRoomIdAndStatusOrderById(roomId, ACTIVE).stream().map(RoomMemberJpaEntity::toDomain)
				.toList();
	}

	@Override
	public List<RoomMember> findAllByUserId(long userId) {
		return members.findByUserIdAndStatus(userId, ACTIVE).stream().map(RoomMemberJpaEntity::toDomain).toList();
	}
}
