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
	private static final String LEFT = "LEFT";
	private static final String REMOVED = "REMOVED";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private long roomId;
	private long userId;
	private String role;
	private String status;
	private Instant joinedAt;
	private Instant endedAt;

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

	/** 나갔거나 내보내진 사람이 다시 들어온다. */
	void rejoin(RoomMember member) {
		role = member.role().name();
		status = ACTIVE;
		joinedAt = member.joinedAt();
		endedAt = null;
	}

	void changeRole(RoomMember member) {
		role = member.role().name();
	}

	void remove(Instant now) {
		status = REMOVED;
		endedAt = now;
	}

	void leave(Instant now) {
		status = LEFT;
		endedAt = now;
	}

	RoomMember toDomain() {
		return new RoomMember(id, roomId, userId, RoomRole.valueOf(role), joinedAt);
	}
}
