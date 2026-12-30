package com.mijeong.trip.application.service;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.trip.application.port.RoomPort;
import com.mijeong.trip.application.usecase.UndoCommandUseCase;
import com.mijeong.trip.application.usecase.UndoneView;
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
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
class UndoCommandService implements UndoCommandUseCase {

	private final DeletionRepository deletionRepository;
	private final PlaceRepository placeRepository;
	private final FolderRepository folderRepository;
	private final ItineraryRepository itineraryRepository;
	private final RoomPort roomPort;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	@Override
	public UndoneView undo(long roomId, long userId, long undoId) {
		int tripDays = roomPort.lockForEdit(roomId, userId);
		// 잠근 뒤에 보므로 두 번 눌러도 한 번만 되돌린다
		Deletion deletion = deletionRepository.find(roomId, undoId).filter(each -> each.isDeletedBy(userId))
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
		if (deletion.isUndone()) {
			throw new BusinessException(ErrorCode.CONFLICT, "이미 되돌렸습니다.");
		}
		Instant now = clock.instant();
		switch (deletion.target()) {
			case PLACE -> restorePlace(roomId, tripDays, undoId, now);
			case PLAN_ITEM -> restorePlanItem(roomId, tripDays, undoId, now);
			case FOLDER -> restoreFolder(roomId, tripDays, deletion.targetId(), undoId, now);
		}
		deletionRepository.markUndone(undoId, now);
		publishUndone(deletion, now);
		return new UndoneView(roomPort.raiseVersion(roomId));
	}

	/** 되돌린 것 한 줄만 적는다. 되돌린 뒤에 읽어야 이름이 보인다. */
	private void publishUndone(Deletion deletion, Instant now) {
		long roomId = deletion.roomId();
		long targetId = deletion.targetId();
		TargetType type = switch (deletion.target()) {
			case PLACE -> TargetType.PLACE;
			case PLAN_ITEM -> TargetType.PLAN_ITEM;
			case FOLDER -> TargetType.FOLDER;
		};
		String name = switch (deletion.target()) {
			case PLACE -> placeRepository.find(roomId, targetId).orElseThrow().name();
			case PLAN_ITEM -> placeNameOfItem(roomId, targetId);
			// 합쳤으면 지운 폴더는 숨은 채라 숨긴 것까지 본다
			case FOLDER -> folderRepository.findIncludingHidden(roomId, targetId).orElseThrow().name();
		};
		events.publishEvent(TripContentChangedEvent.undone(roomId, deletion.userId(), type, targetId, name, now));
	}

	private String placeNameOfItem(long roomId, long itemId) {
		long placeId = itineraryRepository.findAllByRoomId(roomId).stream().filter(item -> item.id() == itemId)
				.findFirst().orElseThrow().placeId();
		return placeRepository.find(roomId, placeId).orElseThrow().name();
	}

	/** 있던 폴더가 없어졌으면 기본 폴더로 돌려놓는다. 함께 숨긴 일정 항목도 되돌린다. */
	private void restorePlace(long roomId, int tripDays, long undoId, Instant now) {
		Place place = placeRepository.findHidden(undoId).getFirst();
		if (place.publicPlaceId() != null
				&& !placeRepository.findAddedPublicPlaceIds(roomId, List.of(place.publicPlaceId())).isEmpty()) {
			throw new BusinessException(ErrorCode.CONFLICT, "이미 다시 담은 곳입니다.");
		}
		List<Folder> folders = folderRepository.findAllByRoomId(roomId);
		long folderId = folders.stream().anyMatch(folder -> folder.id() == place.folderId()) ? place.folderId()
				: defaultFolderId(folders);
		placeRepository.restore(place.id(), folderId, now);
		restoreItems(roomId, tripDays, undoId, itineraryRepository.findHidden(undoId), Set.of(), now);
	}

	private void restorePlanItem(long roomId, int tripDays, long undoId, Instant now) {
		List<PlanItem> hidden = itineraryRepository.findHidden(undoId);
		if (hidden.stream().anyMatch(item -> !placeRepository.existsInRoom(roomId, item.placeId()))) {
			throw new BusinessException(ErrorCode.CONFLICT, "후보지가 삭제되어 되돌릴 수 없습니다.");
		}
		restoreItems(roomId, tripDays, undoId, hidden, Set.of(), now);
	}

	/**
	 * 함께 지운 후보지와 일정 항목도 되돌린다. 그사이 같은 곳을 다시 담은 후보지는 뺀다 (T-89, T-90). 같은 이름의 폴더가
	 * 생겼으면 되살리지 않고 그 폴더에 합친다. 윈도우 파일 탐색기의 폴더 합치기에서 따왔다.
	 */
	private void restoreFolder(long roomId, int tripDays, long folderId, long undoId, Instant now) {
		String name = folderRepository.findIncludingHidden(roomId, folderId).orElseThrow().name();
		Optional<Folder> sameName = folderRepository.findByName(roomId, name);
		long targetId = sameName.map(Folder::id).orElse(folderId);
		if (sameName.isEmpty()) {
			folderRepository.restore(folderId, now);
		}
		List<Place> hidden = placeRepository.findHidden(undoId);
		Set<Long> addedAgain = placeRepository.findAddedPublicPlaceIds(roomId,
				hidden.stream().map(Place::publicPlaceId).filter(Objects::nonNull).toList());
		Set<Long> skipped = new HashSet<>();
		for (Place place : hidden) {
			if (place.publicPlaceId() != null && addedAgain.contains(place.publicPlaceId())) {
				skipped.add(place.id());
			} else {
				placeRepository.restore(place.id(), targetId, now);
			}
		}
		if (sameName.isPresent()) {
			// 빼고 되돌린 것과 따로 지운 후보지도 나중에 되돌리면 합친 폴더로 가게 한다
			placeRepository.moveAllToFolder(folderId, targetId, now);
		}
		restoreItems(roomId, tripDays, undoId, itineraryRepository.findHidden(undoId), skipped, now);
	}

	private void restoreItems(long roomId, int tripDays, long undoId, List<PlanItem> hidden, Set<Long> skippedPlaceIds,
			Instant now) {
		// 지금 보이는 일정에 끼워 넣어야 하므로 다시 보이게 하기 전에 읽는다
		Itinerary itinerary = new Itinerary(roomId, tripDays, itineraryRepository.findAllByRoomId(roomId));
		Itinerary.Repositioned repositioned = itinerary.reposition(hidden, skippedPlaceIds,
				itineraryRepository.findHiddenAfter(roomId, undoId), now);
		itineraryRepository.updatePositions(repositioned.moved());
		// 다시 센 순서가 숨긴 때의 순서와 같아도 저장해야 하므로 먼저 모두 적는다
		itineraryRepository.updatePositions(repositioned.restored());
		itineraryRepository.updatePositions(itinerary.restore(repositioned.restored(), skippedPlaceIds, now));
		itineraryRepository.restore(repositioned.restored().stream()
				.filter(item -> !skippedPlaceIds.contains(item.placeId())).map(PlanItem::id).toList(), now);
	}

	private static long defaultFolderId(List<Folder> folders) {
		return folders.stream().filter(Folder::isDefault).findFirst().orElseThrow().id();
	}
}
