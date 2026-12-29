package com.mijeong.trip.infrastructure.persistence;

import com.mijeong.trip.domain.model.Deletion;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 한계: undone_at은 되돌리기(F-SYNC-04)에서 더한다. */
@Entity
@Table(name = "deletions")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class DeletionJpaEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Getter
	private Long id;
	private long roomId;
	private long userId;
	private String targetType;
	private long targetId;
	private Instant createdAt;

	static DeletionJpaEntity from(Deletion deletion) {
		DeletionJpaEntity entity = new DeletionJpaEntity();
		entity.id = deletion.id();
		entity.roomId = deletion.roomId();
		entity.userId = deletion.userId();
		entity.targetType = deletion.target().name();
		entity.targetId = deletion.targetId();
		entity.createdAt = deletion.createdAt();
		return entity;
	}
}
