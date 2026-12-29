package com.mijeong.trip.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface SpringDataPlaceRepository extends JpaRepository<PlaceJpaEntity, Long> {

	List<PlaceJpaEntity> findByRoomIdAndDeletionIdIsNullOrderById(long roomId);

	boolean existsByIdAndRoomIdAndDeletionIdIsNull(long id, long roomId);

	@Query("""
			SELECT p.publicPlaceId FROM PlaceJpaEntity p
			WHERE p.roomId = :roomId AND p.deletionId IS NULL AND p.publicPlaceId IN :publicPlaceIds""")
	Set<Long> findAddedPublicPlaceIds(long roomId, Collection<Long> publicPlaceIds);
}
