package com.mijeong.trip.application.service;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.global.error.FieldError;
import com.mijeong.trip.application.command.AddPlanItemCommand;
import com.mijeong.trip.application.command.EditPlanItemCommand;
import com.mijeong.trip.application.command.MovePlanItemCommand;
import com.mijeong.trip.application.port.RoomPort;
import com.mijeong.trip.application.usecase.AddedView;
import com.mijeong.trip.application.usecase.ItineraryCommandUseCase;
import com.mijeong.trip.application.usecase.PlanItemEditedView;
import com.mijeong.trip.application.usecase.PlanItemMovedView;
import com.mijeong.trip.application.usecase.RemovedView;
import com.mijeong.trip.domain.model.Deletion;
import com.mijeong.trip.domain.model.Itinerary;
import com.mijeong.trip.domain.model.Itinerary.Change;
import com.mijeong.trip.domain.repository.DeletionRepository;
import com.mijeong.trip.domain.repository.ItineraryRepository;
import com.mijeong.trip.domain.repository.PlaceRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
class ItineraryCommandService implements ItineraryCommandUseCase {

	private final ItineraryRepository itineraryRepository;
	private final PlaceRepository placeRepository;
	private final DeletionRepository deletionRepository;
	private final RoomPort roomPort;
	private final Clock clock;

	@Override
	public AddedView addItem(AddPlanItemCommand command) {
		long roomId = command.roomId();
		Itinerary itinerary = lockAndLoad(roomId, command.userId());
		if (command.placeId() == null) {
			throw BusinessException.invalidInput(List.of(new FieldError("placeId", "담을 후보지를 골라 주세요.")));
		}
		// 틀린 일차(400)를 없는 후보지(404)보다 먼저 알린다 (08의 확인 순서)
		Change change = itinerary.add(command.placeId(), command.dayNumber(), command.beforeItemId(), command.userId(),
				clock.instant());
		if (!placeRepository.existsInRoom(roomId, command.placeId())) {
			throw new BusinessException(ErrorCode.NOT_FOUND);
		}
		itineraryRepository.updatePositions(change.moved());
		long itemId = itineraryRepository.add(change.item());
		return new AddedView(itemId, roomPort.raiseVersion(roomId));
	}

	@Override
	public PlanItemMovedView moveItem(MovePlanItemCommand command) {
		long roomId = command.roomId();
		Itinerary itinerary = lockAndLoad(roomId, command.userId());
		Change change = itinerary.move(command.itemId(), command.dayNumber(), command.beforeItemId(), clock.instant());
		itineraryRepository.updatePositions(change.moved());
		// 한계: 늦게 도착한 것을 건너뛰는 규칙(ageMs)은 P0-나머지(오프라인)에서 더한다
		return new PlanItemMovedView(command.itemId(), roomPort.raiseVersion(roomId), List.of());
	}

	@Override
	public PlanItemEditedView editItem(EditPlanItemCommand command) {
		long roomId = command.roomId();
		Itinerary itinerary = lockAndLoad(roomId, command.userId());
		// 잠근 뒤에 읽은 값에 보낸 칸만 덮으므로, 동시에 고친 다른 칸이 사라지지 않는다 (T-44)
		itineraryRepository.updateNotes(
				itinerary.edit(command.itemId(), command.startTime(), command.memo(), clock.instant()));
		// 한계: 늦게 도착한 것을 건너뛰는 규칙(ageMs)은 P0-나머지(오프라인)에서 더한다
		return new PlanItemEditedView(command.itemId(), roomPort.raiseVersion(roomId), List.of());
	}

	@Override
	public RemovedView removeItem(long roomId, long userId, long itemId) {
		Itinerary itinerary = lockAndLoad(roomId, userId);
		Instant now = clock.instant();
		Change change = itinerary.remove(itemId, now);
		long undoId = deletionRepository.add(Deletion.ofPlanItem(roomId, userId, itemId, now));
		itineraryRepository.hide(itemId, undoId, now);
		itineraryRepository.updatePositions(change.moved());
		return new RemovedView(undoId, roomPort.raiseVersion(roomId));
	}

	/** 앞사람이 바꾼 순서를 보도록 회의실을 잠근 뒤에 읽는다 (T-40). */
	private Itinerary lockAndLoad(long roomId, long userId) {
		int tripDays = roomPort.lockForEdit(roomId, userId);
		return new Itinerary(roomId, tripDays, itineraryRepository.findAllByRoomId(roomId));
	}
}
