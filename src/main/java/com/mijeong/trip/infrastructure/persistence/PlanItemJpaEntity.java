package com.mijeong.trip.infrastructure.persistence;

import com.mijeong.trip.domain.model.PlanItem;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** 한계: start_time과 memo는 시각과 메모를 적는 기능(F-PLAN-03)에서 더한다. */
@Entity
@Table(name = "plan_items")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class PlanItemJpaEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private long roomId;
	private long placeId;
	/** 비어 있으면 날짜 미정 칸. */
	private Integer dayNumber;
	private int position;
	private long createdBy;
	/** 뺐으면 삭제 기록 번호. 비어 있어야 보인다. */
	private Long deletionId;
	private Instant createdAt;
	private Instant updatedAt;

	static PlanItemJpaEntity from(PlanItem item) {
		PlanItemJpaEntity entity = new PlanItemJpaEntity();
		entity.id = item.id();
		entity.roomId = item.roomId();
		entity.placeId = item.placeId();
		entity.dayNumber = item.dayNumber();
		entity.position = item.position();
		entity.createdBy = item.createdBy();
		entity.createdAt = item.createdAt();
		entity.updatedAt = item.updatedAt();
		return entity;
	}

	PlanItem toDomain() {
		return new PlanItem(id, roomId, placeId, dayNumber, position, createdBy, createdAt, updatedAt);
	}
}
