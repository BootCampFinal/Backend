package com.mijeong.trip.infrastructure.persistence;

import com.mijeong.trip.domain.model.Deletion;
import com.mijeong.trip.domain.repository.DeletionRepository;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class DeletionRepositoryAdapter implements DeletionRepository {

	private final SpringDataDeletionRepository deletions;

	@Override
	public long add(Deletion deletion) {
		return deletions.save(DeletionJpaEntity.from(deletion)).getId();
	}

	@Override
	public Optional<Deletion> find(long roomId, long deletionId) {
		return deletions.findByIdAndRoomId(deletionId, roomId).map(DeletionJpaEntity::toDomain);
	}

	@Override
	public void markUndone(long deletionId, Instant now) {
		deletions.markUndone(deletionId, now);
	}

	@Override
	public void deleteAllByRoomId(long roomId) {
		deletions.deleteAllByRoomId(roomId);
	}
}
