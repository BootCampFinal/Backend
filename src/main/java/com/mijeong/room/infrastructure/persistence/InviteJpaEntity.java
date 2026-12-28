package com.mijeong.room.infrastructure.persistence;

import com.mijeong.room.domain.model.Invite;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "invites")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class InviteJpaEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private long roomId;
	private String code;
	private Instant expiresAt;
	private Instant createdAt;

	static InviteJpaEntity from(Invite invite) {
		InviteJpaEntity entity = new InviteJpaEntity();
		entity.roomId = invite.roomId();
		entity.code = invite.code();
		entity.expiresAt = invite.expiresAt();
		entity.createdAt = invite.createdAt();
		return entity;
	}
}
