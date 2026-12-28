package com.mijeong.room.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataRoomMemberRepository extends JpaRepository<RoomMemberJpaEntity, Long> {

	Optional<RoomMemberJpaEntity> findByRoomIdAndUserIdAndStatus(long roomId, long userId, String status);

	List<RoomMemberJpaEntity> findByRoomIdAndStatusOrderById(long roomId, String status);

	List<RoomMemberJpaEntity> findByUserIdAndStatus(long userId, String status);
}
