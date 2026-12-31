package com.mijeong.trip.infrastructure.persistence;

import com.mijeong.trip.domain.model.PlanItem;
import com.mijeong.trip.domain.repository.ItineraryRepository;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;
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
	public void updateNotes(PlanItem item) {
		// UPDATE 문으로 쓰면 시각이 DB의 시간대 설정에 맞춰 밀리므로 엔티티를 고쳐 저장한다
		planItems.findById(item.id()).orElseThrow().changeNotes(item);
	}

	@Override
	public void hide(long itemId, long deletionId, Instant now) {
		planItems.hide(itemId, deletionId, now);
	}

	@Override
	public void hideByPlace(long placeId, long deletionId, Instant now) {
		planItems.hideByPlace(placeId, deletionId, now);
	}

	@Override
	public List<PlanItem> findHidden(long deletionId) {
		return planItems.findHidden(deletionId).stream().map(PlanItemJpaEntity::toDomain).toList();
	}

	@Override
	public List<List<PlanItem>> findHiddenAfter(long roomId, long deletionId) {
		return planItems.findHiddenAfter(roomId, deletionId).stream()
				.collect(Collectors.groupingBy(PlanItemJpaEntity::getDeletionId, LinkedHashMap::new,
						Collectors.mapping(PlanItemJpaEntity::toDomain, Collectors.toList())))
				.values().stream().toList();
	}

	@Override
	public void restore(List<Long> itemIds, Instant now) {
		planItems.restore(itemIds, now);
	}

	@Override
	public List<PlanItem> findAllByRoomId(long roomId) {
		return planItems.findVisible(roomId).stream().map(PlanItemJpaEntity::toDomain).toList();
	}
}
