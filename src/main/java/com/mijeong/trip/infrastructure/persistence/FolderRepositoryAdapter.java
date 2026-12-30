package com.mijeong.trip.infrastructure.persistence;

import com.mijeong.trip.domain.model.Folder;
import com.mijeong.trip.domain.repository.FolderRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class FolderRepositoryAdapter implements FolderRepository {

	private final SpringDataFolderRepository folders;

	@Override
	public long add(Folder folder) {
		return folders.save(FolderJpaEntity.from(folder)).toDomain().id();
	}

	@Override
	public void rename(Folder folder) {
		folders.rename(folder.id(), folder.name(), folder.updatedAt());
	}

	@Override
	public void hide(long folderId, long deletionId, Instant now) {
		folders.hide(folderId, deletionId, now);
	}

	@Override
	public void restore(long folderId, Instant now) {
		folders.restore(folderId, now);
	}

	@Override
	public Optional<Folder> findIncludingHidden(long roomId, long folderId) {
		return folders.findByIdAndRoomId(folderId, roomId).map(FolderJpaEntity::toDomain);
	}

	@Override
	public Optional<Folder> findByName(long roomId, String name) {
		return folders.findFirstByRoomIdAndDeletionIdIsNullAndNameOrderById(roomId, name)
				.map(FolderJpaEntity::toDomain);
	}

	@Override
	public List<Folder> findAllByRoomId(long roomId) {
		return folders.findByRoomIdAndDeletionIdIsNullOrderById(roomId).stream().map(FolderJpaEntity::toDomain)
				.toList();
	}

	@Override
	public void deleteAllByRoomId(long roomId) {
		folders.deleteAllByRoomId(roomId);
	}
}
