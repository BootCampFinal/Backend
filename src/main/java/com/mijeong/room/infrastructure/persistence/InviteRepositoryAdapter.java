package com.mijeong.room.infrastructure.persistence;

import com.mijeong.room.domain.model.Invite;
import com.mijeong.room.domain.repository.InviteRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class InviteRepositoryAdapter implements InviteRepository {

	private final SpringDataInviteRepository invites;

	@Override
	public void add(Invite invite) {
		invites.save(InviteJpaEntity.from(invite));
	}

	@Override
	public void replace(Invite invite) {
		invites.revokeAll(invite.roomId(), invite.createdAt());
		add(invite);
	}

	@Override
	public Optional<Long> findRoomId(String code) {
		return invites.findRoomId(code);
	}

	@Override
	public Optional<Invite> findByCode(String code) {
		return invites.findByCode(code).map(InviteJpaEntity::toDomain);
	}

	@Override
	public Optional<Invite> findLatest(long roomId) {
		return invites.findFirstByRoomIdOrderByIdDesc(roomId).map(InviteJpaEntity::toDomain);
	}
}
