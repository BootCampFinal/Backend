package com.mijeong.trip.infrastructure.persistence;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface SpringDataDeletionRepository extends JpaRepository<DeletionJpaEntity, Long> {

	Optional<DeletionJpaEntity> findByIdAndRoomId(long id, long roomId);

	@Modifying
	@Query("UPDATE DeletionJpaEntity d SET d.undoneAt = :now WHERE d.id = :id")
	void markUndone(long id, Instant now);

	@Modifying
	@Query("DELETE FROM DeletionJpaEntity d WHERE d.roomId = :roomId")
	void deleteAllByRoomId(long roomId);
}
