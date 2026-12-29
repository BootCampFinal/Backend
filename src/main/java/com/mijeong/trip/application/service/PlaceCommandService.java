package com.mijeong.trip.application.service;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.global.error.FieldError;
import com.mijeong.trip.application.command.AddPlaceCommand;
import com.mijeong.trip.application.command.EditPlaceCommand;
import com.mijeong.trip.application.port.PublicPlacePort;
import com.mijeong.trip.application.port.PublicPlacePort.FoundPlace;
import com.mijeong.trip.application.port.RoomPort;
import com.mijeong.trip.application.usecase.AddedView;
import com.mijeong.trip.application.usecase.PlaceCommandUseCase;
import com.mijeong.trip.application.usecase.PlaceEditedView;
import com.mijeong.trip.application.usecase.RemovedView;
import com.mijeong.trip.domain.event.TripContentChangedEvent;
import com.mijeong.trip.domain.event.TripContentChangedEvent.TargetType;
import com.mijeong.trip.domain.model.Deletion;
import com.mijeong.trip.domain.model.Folder;
import com.mijeong.trip.domain.model.Itinerary;
import com.mijeong.trip.domain.model.Place;
import com.mijeong.trip.domain.model.PlaceSource;
import com.mijeong.trip.domain.model.PlanItem;
import com.mijeong.trip.domain.model.Tag;
import com.mijeong.trip.domain.model.TagCode;
import com.mijeong.trip.domain.repository.DeletionRepository;
import com.mijeong.trip.domain.repository.FolderRepository;
import com.mijeong.trip.domain.repository.ItineraryRepository;
import com.mijeong.trip.domain.repository.PlaceRepository;
import com.mijeong.trip.domain.repository.TagRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
class PlaceCommandService implements PlaceCommandUseCase {

	private final PlaceRepository placeRepository;
	private final FolderRepository folderRepository;
	private final TagRepository tagRepository;
	private final ItineraryRepository itineraryRepository;
	private final DeletionRepository deletionRepository;
	private final RoomPort roomPort;
	private final PublicPlacePort publicPlacePort;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	@Override
	public AddedView addPlace(AddPlaceCommand command) {
		long roomId = command.roomId();
		roomPort.lockForEdit(roomId, command.userId());
		Place place;
		if (PlaceSource.PIN.name().equals(command.type())) {
			place = pinPlace(command);
		} else if (PlaceSource.PUBLIC.name().equals(command.type())) {
			place = publicPlace(command);
		} else {
			throw invalid("type", "담을 수 없는 종류입니다.");
		}
		long placeId = placeRepository.add(place);
		events.publishEvent(TripContentChangedEvent.created(roomId, command.userId(), TargetType.PLACE, placeId,
				place.name(), place.createdAt()));
		return new AddedView(placeId, roomPort.raiseVersion(roomId));
	}

	/** 직접 찍은 핀. 태그를 고르지 않으면 기타다. */
	private Place pinPlace(AddPlaceCommand command) {
		Folder folder = findFolder(command.roomId(), command.folderId());
		Tag tag = findTag(command.roomId(), command.tagId(), TagCode.ETC);
		return Place.pin(folder, tag, command.name(), command.latitude(), command.longitude(), command.description(),
				command.userId(), clock.instant());
	}

	private Place publicPlace(AddPlaceCommand command) {
		if (command.publicPlaceId() == null) {
			throw invalid("publicPlaceId", "담을 곳을 골라 주세요.");
		}
		FoundPlace found = publicPlacePort.get(command.publicPlaceId());
		Folder folder = findFolder(command.roomId(), command.folderId());
		Tag tag = findTag(command.roomId(), command.tagId(), found.tagCode());
		Place place = Place.fromPublic(folder, tag, found.id(), found.name(), found.address(), found.latitude(),
				found.longitude(), command.description(), command.userId(), clock.instant());
		// 회의실을 잠근 뒤에 보므로 두 사람이 동시에 담아도 하나만 들어간다
		if (!placeRepository.findAddedPublicPlaceIds(command.roomId(), List.of(found.id())).isEmpty()) {
			throw new BusinessException(ErrorCode.CONFLICT, "이미 담은 곳입니다.");
		}
		return place;
	}

	@Override
	public PlaceEditedView editPlace(EditPlaceCommand command) {
		long roomId = command.roomId();
		roomPort.lockForEdit(roomId, command.userId());
		// 잠근 뒤에 읽으므로 두 사람이 다른 칸을 함께 고쳐도 둘 다 남는다
		Place place = placeRepository.find(roomId, command.placeId())
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
		Place before = place;
		Folder folder = command.folderId() == null ? null : findFolder(roomId, command.folderId());
		Tag tag = command.tagId() == null ? null : findTag(roomId, command.tagId(), TagCode.ETC);
		Instant now = clock.instant();
		if (command.name() != null) {
			place = place.rename(command.name(), now);
		}
		if (command.changesDescription()) {
			place = place.describe(command.description(), now);
		}
		if (command.latitude() != null || command.longitude() != null) {
			place = place.moveTo(command.latitude(), command.longitude(), now);
		}
		if (folder != null) {
			place = place.putIn(folder, now);
		}
		if (tag != null) {
			place = place.tag(tag, now);
		}
		placeRepository.update(place);
		publishEdits(command.userId(), before, place, now);
		// 한계: 늦게 도착한 것을 건너뛰는 규칙(ageMs)은 P0-나머지(오프라인)에서 더한다
		return new PlaceEditedView(command.placeId(), roomPort.raiseVersion(roomId), List.of());
	}

	@Override
	public RemovedView deletePlace(long roomId, long userId, long placeId) {
		int tripDays = roomPort.lockForEdit(roomId, userId);
		// 잠근 뒤에 보므로 두 사람이 동시에 지워도 삭제 기록은 하나만 생긴다
		Place place = placeRepository.find(roomId, placeId)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
		Instant now = clock.instant();
		List<PlanItem> moved = new Itinerary(roomId, tripDays, itineraryRepository.findAllByRoomId(roomId))
				.removePlaces(Set.of(placeId), now);
		long undoId = deletionRepository.add(Deletion.ofPlace(roomId, userId, placeId, now));
		placeRepository.hide(placeId, undoId, now);
		itineraryRepository.hideByPlace(placeId, undoId, now);
		itineraryRepository.updatePositions(moved);
		// 함께 뺀 일정 항목은 따로 적지 않는다
		events.publishEvent(TripContentChangedEvent.deleted(roomId, userId, TargetType.PLACE, placeId, place.name(), now));
		return new RemovedView(undoId, roomPort.raiseVersion(roomId));
	}

	/** 칸마다 한 줄이다. 값이 그대로인 칸은 받는 쪽이 적지 않는다. */
	private void publishEdits(long userId, Place before, Place after, Instant now) {
		publishEdit(userId, after, "name", before.name(), after.name(), now);
		publishEdit(userId, after, "description", before.description(), after.description(), now);
		publishEdit(userId, after, "location", location(before), location(after), now);
		// 번호가 아니라 그때의 이름을 적는다
		// 한계: 폴더 이름은 겹칠 수 있어, 이름이 같은 다른 폴더로 옮기면 적히지 않는다. 겹침을 막거나 값에 번호를 더할 때 바꾼다
		publishEdit(userId, after, "folderId", findFolder(after.roomId(), before.folderId()).name(),
				findFolder(after.roomId(), after.folderId()).name(), now);
		publishEdit(userId, after, "tagId", findTag(after.roomId(), before.tagId(), TagCode.ETC).name(),
				findTag(after.roomId(), after.tagId(), TagCode.ETC).name(), now);
	}

	private void publishEdit(long userId, Place place, String field, @Nullable String oldValue,
			@Nullable String newValue, Instant now) {
		events.publishEvent(TripContentChangedEvent.updated(place.roomId(), userId, TargetType.PLACE, place.id(),
				place.name(), field, oldValue, newValue, now));
	}

	/** 위도,경도. DB가 담는 자릿수로 맞춰야 고치기 전과 후를 글자로 견줄 수 있다. */
	private static String location(Place place) {
		return coordinate(place.latitude()) + "," + coordinate(place.longitude());
	}

	private static String coordinate(BigDecimal value) {
		return value.setScale(7, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
	}

	/** 정하지 않았으면 기본 폴더. 다른 회의실의 폴더는 없는 폴더와 같다 (X-09). */
	private Folder findFolder(long roomId, @Nullable Long folderId) {
		return folderRepository.findAllByRoomId(roomId).stream()
				.filter(folder -> folderId == null ? folder.isDefault() : folderId.equals(folder.id()))
				.findFirst().orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}

	/** 정하지 않았으면 장소 종류에 맞는 태그. */
	private Tag findTag(long roomId, @Nullable Long tagId, TagCode placeCode) {
		return tagRepository.findAllByRoomId(roomId).stream()
				.filter(tag -> tagId == null ? tag.code() == placeCode : tagId.equals(tag.id()))
				.findFirst().orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}

	private static BusinessException invalid(String field, String reason) {
		return BusinessException.invalidInput(List.of(new FieldError(field, reason)));
	}
}
