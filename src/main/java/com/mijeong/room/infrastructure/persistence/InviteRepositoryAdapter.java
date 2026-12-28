package com.mijeong.room.infrastructure.persistence;

import com.mijeong.room.domain.model.Invite;
import com.mijeong.room.domain.repository.InviteRepository;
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
}
