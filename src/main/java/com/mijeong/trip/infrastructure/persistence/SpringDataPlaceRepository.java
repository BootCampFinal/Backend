package com.mijeong.trip.infrastructure.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface SpringDataPlaceRepository extends JpaRepository<PlaceJpaEntity, Long> {

	List<PlaceJpaEntity> findByRoomIdAndDeletionIdIsNullOrderById(long roomId);

	Optional<PlaceJpaEntity> findByIdAndRoomIdAndDeletionIdIsNull(long id, long roomId);

	@Modifying
	@Query("UPDATE PlaceJpaEntity p SET p.folderId = :toFolderId, p.updatedAt = :now WHERE p.folderId = :fromFolderId")
	void moveAllToFolder(long fromFolderId, long toFolderId, Instant now);

	@Modifying
	@Query("""
			UPDATE PlaceJpaEntity p SET p.name = :name, p.description = :description, p.tagId = :tagId,
				p.folderId = :folderId, p.latitude = :latitude, p.longitude = :longitude, p.updatedAt = :now
			WHERE p.id = :id""")
	void update(long id, String name, @Nullable String description, long tagId, long folderId, BigDecimal latitude,
			BigDecimal longitude, Instant now);

	@Modifying
	@Query("UPDATE PlaceJpaEntity p SET p.tagId = :toTagId, p.updatedAt = :now WHERE p.tagId = :fromTagId")
	void changeTag(long fromTagId, long toTagId, Instant now);

	List<PlaceJpaEntity> findByDeletionIdOrderById(long deletionId);

	@Modifying
	@Query("""
			UPDATE PlaceJpaEntity p SET p.deletionId = NULL, p.folderId = :folderId, p.updatedAt = :now
			WHERE p.id = :id""")
	void restore(long id, long folderId, Instant now);

	boolean existsByIdAndRoomIdAndDeletionIdIsNull(long id, long roomId);

	@Query("""
			SELECT p.publicPlaceId FROM PlaceJpaEntity p
			WHERE p.roomId = :roomId AND p.deletionId IS NULL AND p.publicPlaceId IN :publicPlaceIds""")
	Set<Long> findAddedPublicPlaceIds(long roomId, Collection<Long> publicPlaceIds);

	@Modifying
	@Query("UPDATE PlaceJpaEntity p SET p.deletionId = :deletionId, p.updatedAt = :now WHERE p.id = :id")
	void hide(long id, long deletionId, Instant now);

	@Modifying
	@Query("DELETE FROM PlaceJpaEntity p WHERE p.roomId = :roomId")
	void deleteAllByRoomId(long roomId);
}
