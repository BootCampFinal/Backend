package com.mijeong.trip.infrastructure.persistence;

import com.mijeong.trip.domain.model.PlanItem;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalTime;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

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
	/** 한국 시각을 적은 그대로 넣는다. 이 표시가 없으면 DB의 시간대 설정(UTC)에 맞춰 9시간 밀린다. */
	@JdbcTypeCode(SqlTypes.LOCAL_TIME)
	private LocalTime startTime;
	private String memo;
	private long createdBy;
	/** 뺐으면 삭제 기록 번호. 비어 있어야 보인다. */
	@lombok.Getter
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
		entity.startTime = item.startTime();
		entity.memo = item.memo();
		entity.createdBy = item.createdBy();
		entity.createdAt = item.createdAt();
		entity.updatedAt = item.updatedAt();
		return entity;
	}

	void changeNotes(PlanItem item) {
		startTime = item.startTime();
		memo = item.memo();
		updatedAt = item.updatedAt();
	}

	PlanItem toDomain() {
		return new PlanItem(id, roomId, placeId, dayNumber, position, startTime, memo, createdBy, createdAt,
				updatedAt);
	}
}
