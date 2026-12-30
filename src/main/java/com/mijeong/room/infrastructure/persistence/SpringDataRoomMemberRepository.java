package com.mijeong.room.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataRoomMemberRepository extends JpaRepository<RoomMemberJpaEntity, Long> {

	/** 나갔거나 내보내진 사람도 찾는다. */
	Optional<RoomMemberJpaEntity> findByRoomIdAndUserId(long roomId, long userId);

	List<RoomMemberJpaEntity> findByRoomId(long roomId);

	int countByRoomIdAndStatus(long roomId, String status);

	Optional<RoomMemberJpaEntity> findByRoomIdAndUserIdAndStatus(long roomId, long userId, String status);

	Optional<RoomMemberJpaEntity> findByIdAndRoomIdAndStatus(long id, long roomId, String status);

	List<RoomMemberJpaEntity> findByRoomIdAndStatusOrderById(long roomId, String status);

	List<RoomMemberJpaEntity> findByUserIdAndStatus(long userId, String status);
}
