package com.mijeong.history.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface SpringDataChangeLogRepository extends JpaRepository<ChangeLogJpaEntity, Long> {

	@Query("""
			SELECT COUNT(c) FROM ChangeLogJpaEntity c
			WHERE c.roomId = :roomId AND c.id > :id AND c.action IN ('DELETE', 'UNDO')
			AND ((c.targetType = :targetType AND c.targetId = :targetId) OR c.targetType IN :types)""")
	long countRemovalsAfter(long roomId, String targetType, long targetId, Collection<String> types, long id);

	@Modifying
	@Query("DELETE FROM ChangeLogJpaEntity c WHERE c.roomId = :roomId")
	void deleteAllByRoomId(long roomId);

	Optional<ChangeLogJpaEntity> findFirstByRoomIdAndTargetTypeAndTargetIdAndFieldOrderByIdDesc(long roomId,
			String targetType, long targetId, String field);

	List<ChangeLogJpaEntity> findByRoomIdOrderByIdDesc(long roomId, Limit limit);

	List<ChangeLogJpaEntity> findByRoomIdAndIdLessThanOrderByIdDesc(long roomId, long before, Limit limit);
}
