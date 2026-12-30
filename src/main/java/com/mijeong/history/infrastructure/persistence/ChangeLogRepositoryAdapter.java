package com.mijeong.history.infrastructure.persistence;

import com.mijeong.history.domain.model.ChangeLog;
import com.mijeong.history.domain.repository.ChangeLogRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class ChangeLogRepositoryAdapter implements ChangeLogRepository {

	private final SpringDataChangeLogRepository logs;

	@Override
	public void add(ChangeLog log) {
		logs.save(ChangeLogJpaEntity.from(log));
	}

	@Override
	public void update(ChangeLog log) {
		logs.save(ChangeLogJpaEntity.from(log));
	}

	@Override
	public void delete(long id) {
		logs.deleteById(id);
	}

	@Override
	public void deleteAllByRoomId(long roomId) {
		logs.deleteAllByRoomId(roomId);
	}

	@Override
	public Optional<ChangeLog> findLast(long roomId, String targetType, long targetId, String field) {
		return logs.findFirstByRoomIdAndTargetTypeAndTargetIdAndFieldOrderByIdDesc(roomId, targetType, targetId, field)
				.map(ChangeLogJpaEntity::toDomain);
	}

	@Override
	public boolean existsRemovalAfter(long roomId, String targetType, long targetId, long id) {
		return logs.existsByRoomIdAndTargetTypeAndTargetIdAndActionInAndIdGreaterThan(roomId, targetType, targetId,
				List.of("DELETE", "UNDO"), id);
	}

	@Override
	public List<ChangeLog> findRecent(long roomId, @Nullable Long before, int limit) {
		List<ChangeLogJpaEntity> found = before == null
				? logs.findByRoomIdOrderByIdDesc(roomId, Limit.of(limit))
				: logs.findByRoomIdAndIdLessThanOrderByIdDesc(roomId, before, Limit.of(limit));
		return found.stream().map(ChangeLogJpaEntity::toDomain).toList();
	}
}
