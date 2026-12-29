package com.mijeong.trip.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface SpringDataDeletionRepository extends JpaRepository<DeletionJpaEntity, Long> {

	/** 지운 후보지는 적지 않는다. 되돌릴 때 있던 폴더가 없으면 기본 폴더로 간다. */
	@Modifying
	@Query(value = """
			INSERT INTO deletion_moved_places (deletion_id, place_id)
			SELECT :deletionId, id FROM places WHERE folder_id = :folderId AND deletion_id IS NULL""",
			nativeQuery = true)
	void addMovedPlaces(long deletionId, long folderId);

	@Modifying
	@Query("DELETE FROM DeletionJpaEntity d WHERE d.roomId = :roomId")
	void deleteAllByRoomId(long roomId);
}
