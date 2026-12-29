package com.mijeong.trip.infrastructure.persistence;

import com.mijeong.trip.domain.model.Deletion;
import com.mijeong.trip.domain.repository.DeletionRepository;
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
	public void addMovedPlaces(long deletionId, long folderId) {
		deletions.addMovedPlaces(deletionId, folderId);
	}

	@Override
	public void deleteAllByRoomId(long roomId) {
		deletions.deleteAllByRoomId(roomId);
	}
}
