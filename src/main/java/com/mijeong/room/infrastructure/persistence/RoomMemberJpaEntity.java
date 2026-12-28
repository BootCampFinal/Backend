package com.mijeong.room.infrastructure.persistence;

import com.mijeong.room.domain.model.RoomMember;
import com.mijeong.room.domain.model.RoomRole;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "room_members")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class RoomMemberJpaEntity {

	static final String ACTIVE = "ACTIVE";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private long roomId;
	private long userId;
	private String role;
	private String status;
	private Instant joinedAt;

	static RoomMemberJpaEntity from(RoomMember member) {
		RoomMemberJpaEntity entity = new RoomMemberJpaEntity();
		entity.id = member.id();
		entity.roomId = member.roomId();
		entity.userId = member.userId();
		entity.role = member.role().name();
		entity.status = ACTIVE;
		entity.joinedAt = member.joinedAt();
		return entity;
	}

	RoomMember toDomain() {
		return new RoomMember(id, roomId, userId, RoomRole.valueOf(role), joinedAt);
	}
}
