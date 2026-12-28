package com.mijeong.trip.application.service;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.trip.application.port.RoomPort;
import com.mijeong.trip.application.usecase.AddedView;
import com.mijeong.trip.application.usecase.FolderCommandUseCase;
import com.mijeong.trip.application.usecase.FolderRenamedView;
import com.mijeong.trip.domain.model.Folder;
import com.mijeong.trip.domain.repository.FolderRepository;
import java.time.Clock;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
class FolderCommandService implements FolderCommandUseCase {

	private final FolderRepository folderRepository;
	private final RoomPort roomPort;
	private final Clock clock;

	@Override
	public AddedView createFolder(long roomId, long userId, @Nullable String name) {
		roomPort.lockForEdit(roomId, userId);
		long folderId = folderRepository.add(Folder.create(roomId, name, clock.instant()));
		return new AddedView(folderId, roomPort.raiseVersion(roomId));
	}

	@Override
	public FolderRenamedView renameFolder(long roomId, long userId, long folderId, @Nullable String name) {
		roomPort.lockForEdit(roomId, userId);
		Folder folder = folderRepository.findAllByRoomId(roomId).stream()
				.filter(each -> each.id() == folderId)
				.findFirst().orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
		folderRepository.rename(folder.rename(name, clock.instant()));
		// 한계: 늦게 도착한 것을 건너뛰는 규칙(ageMs)은 P0-나머지(오프라인)에서 더한다
		return new FolderRenamedView(folderId, roomPort.raiseVersion(roomId), List.of());
	}
}
