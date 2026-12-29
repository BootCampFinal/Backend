package com.mijeong.history.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataChangeLogRepository extends JpaRepository<ChangeLogJpaEntity, Long> {

	Optional<ChangeLogJpaEntity> findFirstByRoomIdAndTargetTypeAndTargetIdAndFieldOrderByIdDesc(long roomId,
			String targetType, long targetId, String field);

	List<ChangeLogJpaEntity> findByRoomIdOrderByIdDesc(long roomId, Limit limit);

	List<ChangeLogJpaEntity> findByRoomIdAndIdLessThanOrderByIdDesc(long roomId, long before, Limit limit);
}
