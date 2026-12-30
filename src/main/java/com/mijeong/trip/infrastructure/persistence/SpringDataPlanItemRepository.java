package com.mijeong.trip.infrastructure.persistence;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface SpringDataPlanItemRepository extends JpaRepository<PlanItemJpaEntity, Long> {

	@Query("""
			SELECT i FROM PlanItemJpaEntity i WHERE i.roomId = :roomId AND i.deletionId IS NULL
			ORDER BY i.dayNumber NULLS LAST, i.position, i.id""")
	List<PlanItemJpaEntity> findVisible(long roomId);

	@Modifying
	@Query("UPDATE PlanItemJpaEntity i SET i.dayNumber = :dayNumber, i.position = :position, i.updatedAt = :now WHERE i.id = :id")
	void updatePosition(long id, @Nullable Integer dayNumber, int position, Instant now);

	@Modifying
	@Query("UPDATE PlanItemJpaEntity i SET i.deletionId = :deletionId, i.updatedAt = :now WHERE i.id = :id")
	void hide(long id, long deletionId, Instant now);

	@Modifying
	@Query("""
			UPDATE PlanItemJpaEntity i SET i.deletionId = :deletionId, i.updatedAt = :now
			WHERE i.placeId = :placeId AND i.deletionId IS NULL""")
	void hideByPlace(long placeId, long deletionId, Instant now);

	@Query("""
			SELECT i FROM PlanItemJpaEntity i WHERE i.deletionId = :deletionId
			ORDER BY i.dayNumber NULLS LAST, i.position, i.id""")
	List<PlanItemJpaEntity> findHidden(long deletionId);

	@Query("""
			SELECT i FROM PlanItemJpaEntity i WHERE i.roomId = :roomId AND i.deletionId IN
			(SELECT d.id FROM DeletionJpaEntity d WHERE d.roomId = :roomId AND d.id > :deletionId AND d.undoneAt IS NULL)
			ORDER BY i.deletionId, i.dayNumber NULLS LAST, i.position, i.id""")
	List<PlanItemJpaEntity> findHiddenAfter(long roomId, long deletionId);

	@Modifying
	@Query("UPDATE PlanItemJpaEntity i SET i.deletionId = NULL, i.updatedAt = :now WHERE i.id IN :ids")
	void restore(Collection<Long> ids, Instant now);
}
