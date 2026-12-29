package com.mijeong.room.infrastructure.persistence;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface SpringDataInviteRepository extends JpaRepository<InviteJpaEntity, Long> {

	/** 엔티티로 읽지 않는다. JPA가 기억해 둔 옛 값이 회의실을 잠근 뒤의 조회에 섞이지 않게 하려는 것이다. */
	@Query("SELECT i.roomId FROM InviteJpaEntity i WHERE i.code = :code")
	Optional<Long> findRoomId(String code);

	@Modifying
	@Query("UPDATE InviteJpaEntity i SET i.revokedAt = :now WHERE i.roomId = :roomId AND i.revokedAt IS NULL")
	void revokeAll(long roomId, Instant now);

	Optional<InviteJpaEntity> findByCode(String code);

	Optional<InviteJpaEntity> findFirstByRoomIdOrderByIdDesc(long roomId);
}
