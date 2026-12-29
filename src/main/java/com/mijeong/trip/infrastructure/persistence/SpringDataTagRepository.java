package com.mijeong.trip.infrastructure.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataTagRepository extends JpaRepository<TagJpaEntity, Long> {

	List<TagJpaEntity> findByRoomIdOrderById(long roomId);

	boolean existsByRoomIdAndName(long roomId, String name);
}
