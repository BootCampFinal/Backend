package com.mijeong.room.application.service;

import com.mijeong.room.application.command.CreateRoomCommand;
import com.mijeong.room.application.command.EditRoomCommand;
import com.mijeong.room.application.port.TripPlanPort;
import com.mijeong.room.application.usecase.RoomCommandUseCase;
import com.mijeong.room.application.usecase.RoomCreatedView;
import com.mijeong.room.application.usecase.RoomEditUseCase;
import com.mijeong.room.application.usecase.RoomEditedView;
import com.mijeong.room.domain.event.RoomContentChangedEvent;
import com.mijeong.room.domain.event.RoomDeletedEvent;
import com.mijeong.room.domain.model.Invite;
import com.mijeong.room.domain.model.Journey;
import com.mijeong.room.domain.model.Room;
import com.mijeong.room.domain.model.RoomInfo;
import com.mijeong.room.domain.model.RoomMember;
import com.mijeong.room.domain.repository.InviteRepository;
import com.mijeong.room.domain.repository.RoomMemberRepository;
import com.mijeong.room.domain.repository.RoomRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
class RoomCommandService implements RoomCommandUseCase {

	private final RoomRepository roomRepository;
	private final RoomMemberRepository roomMemberRepository;
	private final InviteRepository inviteRepository;
	private final TripPlanPort tripPlanPort;
	private final RoomEditUseCase roomEditUseCase;
	private final RoomAccess roomAccess;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	@Override
	@Transactional
	public RoomCreatedView createRoom(CreateRoomCommand command) {
		RoomInfo info = RoomInfo.of(command.name(), command.description(), command.startDate(), command.endDate());
		Journey journey = Journey.of(command.departure(), command.destination(), command.transport());
		Instant now = clock.instant();
		Room room = roomRepository.add(Room.create(info, journey, now));
		roomMemberRepository.add(RoomMember.owner(room.getId(), command.userId(), now));
		inviteRepository.add(Invite.create(room.getId(), now));
		tripPlanPort.createDefaults(room.getId());
		return new RoomCreatedView(room.getId(), room.getVersion());
	}

	@Override
	@Transactional
	public RoomEditedView editRoom(EditRoomCommand command) {
		long roomId = command.roomId();
		int oldTripDays = roomEditUseCase.lockForEdit(roomId, command.userId());
		// 잠근 뒤에 읽은 값에 보낸 칸만 덮으므로, 동시에 고친 다른 칸이 사라지지 않는다
		Room room = roomRepository.findById(roomId).orElseThrow();
		RoomInfo info = room.getInfo()
				.change(command.name(), command.description(), command.startDate(), command.endDate());
		Journey journey = room.getJourney()
				.change(command.departure(), command.destination(), command.transport());
		Room changed = room.changeInfo(info, journey);
		roomRepository.update(changed);
		publishEdits(command, room, changed);
		int moved = info.tripDays() < oldTripDays ? tripPlanPort.moveItemsAfter(roomId, info.tripDays()) : 0;
		// 한계: 늦게 도착한 것을 건너뛰는 규칙(ageMs)은 P0-나머지(오프라인)에서 더한다
		return new RoomEditedView(roomId, roomEditUseCase.raiseVersion(roomId), moved, List.of());
	}

	/** 칸마다 한 줄이다. 값이 그대로인 칸은 받는 쪽이 적지 않는다. 기간을 줄여 옮겨진 일정은 적지 않는다. */
	private void publishEdits(EditRoomCommand command, Room oldRoom, Room newRoom) {
		Instant now = clock.instant();
		RoomInfo before = oldRoom.getInfo();
		RoomInfo after = newRoom.getInfo();
		publishEdit(command, after, "name", before.name(), after.name(), now);
		publishEdit(command, after, "description", before.description(), after.description(), now);
		publishEdit(command, after, "startDate", before.startDate(), after.startDate(), now);
		publishEdit(command, after, "endDate", before.endDate(), after.endDate(), now);
		Journey from = oldRoom.getJourney();
		Journey to = newRoom.getJourney();
		publishEdit(command, after, "departure", from.departure(), to.departure(), now);
		publishEdit(command, after, "destination", from.destination(), to.destination(), now);
		publishEdit(command, after, "transport", from.transport(), to.transport(), now);
	}

	private void publishEdit(EditRoomCommand command, RoomInfo after, String field, @Nullable Object oldValue,
			@Nullable Object newValue, Instant now) {
		events.publishEvent(new RoomContentChangedEvent(command.roomId(), command.userId(), after.name(), field,
				Objects.toString(oldValue, null), Objects.toString(newValue, null), now));
	}

	@Override
	@Transactional
	public void deleteRoom(long roomId, long userId, @Nullable String name) {
		// 다른 사람이 고치는 중이면 끝난 뒤에 지운다. 그래야 지운 뒤에 남는 자료가 없다
		roomRepository.lock(roomId);
		roomAccess.requireOwner(roomId, userId);
		roomRepository.findById(roomId).orElseThrow().requireSameName(name);
		// 여행 계획에는 rooms를 가리키는 외래 키가 없어, 지우지 않으면 그대로 남는다
		tripPlanPort.deleteAll(roomId);
		roomRepository.delete(roomId);
		events.publishEvent(new RoomDeletedEvent(roomId));
	}
}
