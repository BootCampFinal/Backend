package com.mijeong.trip.application.service;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.trip.application.port.RoomPort;
import com.mijeong.trip.application.usecase.AddedView;
import com.mijeong.trip.application.usecase.FolderCommandUseCase;
import com.mijeong.trip.application.usecase.FolderRenamedView;
import com.mijeong.trip.application.usecase.RemovedView;
import com.mijeong.trip.domain.event.TripContentChangedEvent;
import com.mijeong.trip.domain.event.TripContentChangedEvent.TargetType;
import com.mijeong.trip.domain.model.Deletion;
import com.mijeong.trip.domain.model.Folder;
import com.mijeong.trip.domain.model.Itinerary;
import com.mijeong.trip.domain.model.Place;
import com.mijeong.trip.domain.model.PlanItem;
import com.mijeong.trip.domain.repository.DeletionRepository;
import com.mijeong.trip.domain.repository.FolderRepository;
import com.mijeong.trip.domain.repository.ItineraryRepository;
import com.mijeong.trip.domain.repository.PlaceRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
class FolderCommandService implements FolderCommandUseCase {

	private final FolderRepository folderRepository;
	private final PlaceRepository placeRepository;
	private final DeletionRepository deletionRepository;
	private final ItineraryRepository itineraryRepository;
	private final RoomPort roomPort;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	@Override
	public AddedView createFolder(long roomId, long userId, @Nullable String name) {
		roomPort.lockForEdit(roomId, userId);
		Folder folder = Folder.create(roomId, name, clock.instant());
		// 회의실을 잠근 뒤에 보므로 두 사람이 동시에 만들어도 하나만 들어간다
		if (folderRepository.findByName(roomId, folder.name()).isPresent()) {
			throw duplicatedName();
		}
		long folderId = folderRepository.add(folder);
		events.publishEvent(TripContentChangedEvent.created(roomId, userId, TargetType.FOLDER, folderId, folder.name(),
				folder.createdAt()));
		return new AddedView(folderId, roomPort.raiseVersion(roomId));
	}

	@Override
	public FolderRenamedView renameFolder(long roomId, long userId, long folderId, @Nullable String name) {
		roomPort.lockForEdit(roomId, userId);
		Folder folder = findFolder(folderRepository.findAllByRoomId(roomId), folderId);
		Folder renamed = folder.rename(name, clock.instant());
		// 자기 이름은 그대로 저장할 수 있고 대소문자만 바꿀 수도 있다
		// 이름이 그대로면 보지 않는다. 전에 만든 같은 이름의 폴더가 있을 수 있다
		if (!renamed.name().equals(folder.name())
				&& folderRepository.findByName(roomId, renamed.name()).filter(other -> other.id() != folderId).isPresent()) {
			throw duplicatedName();
		}
		folderRepository.rename(renamed);
		events.publishEvent(TripContentChangedEvent.updated(roomId, userId, TargetType.FOLDER, folderId, renamed.name(),
				"name", folder.name(), renamed.name(), renamed.updatedAt()));
		// 한계: 늦게 도착한 것을 건너뛰는 규칙(ageMs)은 P0-나머지(오프라인)에서 더한다
		return new FolderRenamedView(folderId, roomPort.raiseVersion(roomId), List.of());
	}

	@Override
	public RemovedView deleteFolder(long roomId, long userId, long folderId) {
		int tripDays = roomPort.lockForEdit(roomId, userId);
		// 잠근 뒤에 보므로 두 사람이 동시에 지워도 삭제 기록은 하나만 생긴다
		List<Folder> folders = folderRepository.findAllByRoomId(roomId);
		Folder folder = findFolder(folders, folderId);
		if (folder.isDefault()) {
			throw new BusinessException(ErrorCode.CONFLICT);
		}
		Instant now = clock.instant();
		Set<Long> placeIds = placeRepository.findAllByRoomId(roomId).stream()
				.filter(place -> place.folderId() == folderId).map(Place::id).collect(Collectors.toSet());
		List<PlanItem> moved = new Itinerary(roomId, tripDays, itineraryRepository.findAllByRoomId(roomId))
				.removePlaces(placeIds, now);
		long undoId = deletionRepository.add(Deletion.ofFolder(roomId, userId, folderId, now));
		placeIds.forEach(placeId -> {
			placeRepository.hide(placeId, undoId, now);
			itineraryRepository.hideByPlace(placeId, undoId, now);
		});
		itineraryRepository.updatePositions(moved);
		folderRepository.hide(folderId, undoId, now);
		// 함께 지운 후보지와 일정 항목은 따로 적지 않는다
		events.publishEvent(TripContentChangedEvent.deleted(roomId, userId, TargetType.FOLDER, folderId, folder.name(),
				now));
		return new RemovedView(undoId, roomPort.raiseVersion(roomId));
	}

	private static BusinessException duplicatedName() {
		return new BusinessException(ErrorCode.CONFLICT, "이미 있는 폴더입니다.");
	}

	/** 다른 회의실의 폴더와 지운 폴더는 없는 폴더와 같다. */
	private Folder findFolder(List<Folder> folders, long folderId) {
		return folders.stream().filter(each -> each.id() == folderId).findFirst()
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}
}
