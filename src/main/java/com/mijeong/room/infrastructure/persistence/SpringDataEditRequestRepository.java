package com.mijeong.room.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataEditRequestRepository extends JpaRepository<EditRequestJpaEntity, Long> {

	Optional<EditRequestJpaEntity> findByIdAndRoomId(long id, long roomId);

	Optional<EditRequestJpaEntity> findByRoomIdAndMemberIdAndStatus(long roomId, long memberId, String status);

	List<EditRequestJpaEntity> findByRoomIdAndStatusOrderById(long roomId, String status);
}
