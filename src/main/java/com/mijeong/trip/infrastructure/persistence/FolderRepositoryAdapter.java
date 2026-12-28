package com.mijeong.trip.infrastructure.persistence;

import com.mijeong.trip.domain.model.Folder;
import com.mijeong.trip.domain.repository.FolderRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class FolderRepositoryAdapter implements FolderRepository {

	private final SpringDataFolderRepository folders;

	@Override
	public void add(Folder folder) {
		folders.save(FolderJpaEntity.from(folder));
	}

	@Override
	public List<Folder> findAllByRoomId(long roomId) {
		return folders.findByRoomIdAndDeletionIdIsNullOrderById(roomId).stream().map(FolderJpaEntity::toDomain)
				.toList();
	}
}
