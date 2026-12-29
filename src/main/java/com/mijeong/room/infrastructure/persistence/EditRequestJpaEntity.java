package com.mijeong.room.infrastructure.persistence;

import com.mijeong.room.domain.model.EditRequest;
import com.mijeong.room.domain.model.EditRequestStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "edit_requests")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class EditRequestJpaEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private long roomId;
	private long memberId;
	private String status;
	private Instant createdAt;
	private Instant decidedAt;

	static EditRequestJpaEntity from(EditRequest request) {
		EditRequestJpaEntity entity = new EditRequestJpaEntity();
		entity.id = request.id();
		entity.roomId = request.roomId();
		entity.memberId = request.memberId();
		entity.status = request.status().name();
		entity.createdAt = request.createdAt();
		entity.decidedAt = request.decidedAt();
		return entity;
	}

	void changeStatus(EditRequest request) {
		status = request.status().name();
		decidedAt = request.decidedAt();
	}

	EditRequest toDomain() {
		return new EditRequest(id, roomId, memberId, EditRequestStatus.valueOf(status), createdAt, decidedAt);
	}
}
