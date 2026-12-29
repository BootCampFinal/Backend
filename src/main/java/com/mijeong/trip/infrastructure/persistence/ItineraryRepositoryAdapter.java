package com.mijeong.trip.infrastructure.persistence;

import com.mijeong.trip.domain.model.PlanItem;
import com.mijeong.trip.domain.repository.ItineraryRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class ItineraryRepositoryAdapter implements ItineraryRepository {

	private final SpringDataPlanItemRepository planItems;

	@Override
	public long add(PlanItem item) {
		return planItems.save(PlanItemJpaEntity.from(item)).toDomain().id();
	}

	@Override
	public void updatePositions(List<PlanItem> items) {
		items.forEach(item -> planItems.updatePosition(item.id(), item.dayNumber(), item.position(), item.updatedAt()));
	}

	@Override
	public List<PlanItem> findAllByRoomId(long roomId) {
		return planItems.findVisible(roomId).stream().map(PlanItemJpaEntity::toDomain).toList();
	}
}
