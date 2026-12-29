package com.mijeong.trip.infrastructure.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;

interface SpringDataTagRepository extends JpaRepository<TagJpaEntity, Long> {

	List<TagJpaEntity> findByRoomIdOrderById(long roomId);

	boolean existsByRoomIdAndName(long roomId, String name);

	@Modifying
	@Query("DELETE FROM TagJpaEntity t WHERE t.roomId = :roomId")
	void deleteAllByRoomId(long roomId);
}
