package com.mijeong.trip.infrastructure.persistence;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface SpringDataPlaceRepository extends JpaRepository<PlaceJpaEntity, Long> {

	List<PlaceJpaEntity> findByRoomIdAndDeletionIdIsNullOrderById(long roomId);

	@Modifying
	@Query("""
			UPDATE PlaceJpaEntity p SET p.folderId = :toFolderId, p.updatedAt = :now
			WHERE p.folderId = :fromFolderId AND p.deletionId IS NULL""")
	void moveFolder(long fromFolderId, long toFolderId, Instant now);

	@Modifying
	@Query("UPDATE PlaceJpaEntity p SET p.tagId = :toTagId, p.updatedAt = :now WHERE p.tagId = :fromTagId")
	void changeTag(long fromTagId, long toTagId, Instant now);

	boolean existsByIdAndRoomIdAndDeletionIdIsNull(long id, long roomId);

	@Query("""
			SELECT p.publicPlaceId FROM PlaceJpaEntity p
			WHERE p.roomId = :roomId AND p.deletionId IS NULL AND p.publicPlaceId IN :publicPlaceIds""")
	Set<Long> findAddedPublicPlaceIds(long roomId, Collection<Long> publicPlaceIds);

	@Modifying
	@Query("UPDATE PlaceJpaEntity p SET p.deletionId = :deletionId, p.updatedAt = :now WHERE p.id = :id")
	void hide(long id, long deletionId, Instant now);
}
