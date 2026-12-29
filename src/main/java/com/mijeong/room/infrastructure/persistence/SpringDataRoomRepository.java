package com.mijeong.room.infrastructure.persistence;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface SpringDataRoomRepository extends JpaRepository<RoomJpaEntity, Long> {

	List<RoomJpaEntity> findByIdInOrderByUpdatedAtDescIdDesc(Collection<Long> ids);

	/** 엔티티로 읽지 않는다. JPA가 기억해 둔 옛 값이 뒤의 조회에 섞이지 않게 하려는 것이다. */
	@Query(value = "SELECT id FROM rooms WHERE id = :id FOR UPDATE", nativeQuery = true)
	Optional<Long> lock(long id);

	@Modifying
	@Query("DELETE FROM RoomJpaEntity r WHERE r.id = :id")
	void deleteRoomById(long id);

	/** 앞에서 바꾼 것을 먼저 저장하고, 옛 버전을 기억하지 않게 비운다. */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("UPDATE RoomJpaEntity r SET r.version = r.version + 1, r.updatedAt = :now WHERE r.id = :id")
	void raiseVersion(long id, Instant now);

	@Query("SELECT r.version FROM RoomJpaEntity r WHERE r.id = :id")
	long findVersion(long id);
}
