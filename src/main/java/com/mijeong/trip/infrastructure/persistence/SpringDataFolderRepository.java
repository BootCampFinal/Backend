package com.mijeong.trip.infrastructure.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataFolderRepository extends JpaRepository<FolderJpaEntity, Long> {

	List<FolderJpaEntity> findByRoomIdAndDeletionIdIsNullOrderById(long roomId);
}
