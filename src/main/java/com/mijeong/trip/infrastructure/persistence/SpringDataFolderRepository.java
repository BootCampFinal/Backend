package com.mijeong.trip.infrastructure.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface SpringDataFolderRepository extends JpaRepository<FolderJpaEntity, Long> {

	List<FolderJpaEntity> findByRoomIdAndDeletionIdIsNullOrderById(long roomId);

	Optional<FolderJpaEntity> findByIdAndRoomId(long id, long roomId);

	Optional<FolderJpaEntity> findFirstByRoomIdAndDeletionIdIsNullAndNameOrderById(long roomId, String name);

	@Modifying
	@Query("UPDATE FolderJpaEntity f SET f.name = :name, f.updatedAt = :now WHERE f.id = :id")
	void rename(long id, String name, Instant now);

	@Modifying
	@Query("UPDATE FolderJpaEntity f SET f.deletionId = :deletionId, f.updatedAt = :now WHERE f.id = :id")
	void hide(long id, long deletionId, Instant now);

	@Modifying
	@Query("UPDATE FolderJpaEntity f SET f.deletionId = NULL, f.updatedAt = :now WHERE f.id = :id")
	void restore(long id, Instant now);

	@Modifying
	@Query("DELETE FROM FolderJpaEntity f WHERE f.roomId = :roomId")
	void deleteAllByRoomId(long roomId);
}
