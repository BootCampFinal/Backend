package com.mijeong.history.infrastructure.persistence;

import com.mijeong.history.domain.model.ChangeLog;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "change_logs")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class ChangeLogJpaEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private long roomId;
	private long userId;
	private String action;
	private String targetType;
	private long targetId;
	private String targetName;
	private String field;
	private String oldValue;
	private String newValue;
	private Instant changedAt;

	static ChangeLogJpaEntity from(ChangeLog log) {
		ChangeLogJpaEntity entity = new ChangeLogJpaEntity();
		entity.id = log.id();
		entity.roomId = log.roomId();
		entity.userId = log.userId();
		entity.action = log.action();
		entity.targetType = log.targetType();
		entity.targetId = log.targetId();
		entity.targetName = log.targetName();
		entity.field = log.field();
		entity.oldValue = log.oldValue();
		entity.newValue = log.newValue();
		entity.changedAt = log.changedAt();
		return entity;
	}

	ChangeLog toDomain() {
		return new ChangeLog(id, roomId, userId, action, targetType, targetId, targetName, field, oldValue, newValue,
				changedAt);
	}
}
