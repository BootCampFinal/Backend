package com.mijeong.room.application.service;

import com.mijeong.room.application.command.CreateRoomCommand;
import com.mijeong.room.application.port.TripPlanPort;
import com.mijeong.room.application.usecase.RoomCommandUseCase;
import com.mijeong.room.application.usecase.RoomCreatedView;
import com.mijeong.room.domain.model.Invite;
import com.mijeong.room.domain.model.Room;
import com.mijeong.room.domain.model.RoomInfo;
import com.mijeong.room.domain.model.RoomMember;
import com.mijeong.room.domain.repository.InviteRepository;
import com.mijeong.room.domain.repository.RoomMemberRepository;
import com.mijeong.room.domain.repository.RoomRepository;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
class RoomCommandService implements RoomCommandUseCase {

	private final RoomRepository roomRepository;
	private final RoomMemberRepository roomMemberRepository;
	private final InviteRepository inviteRepository;
	private final TripPlanPort tripPlanPort;
	private final Clock clock;

	@Override
	@Transactional
	public RoomCreatedView createRoom(CreateRoomCommand command) {
		RoomInfo info = RoomInfo.of(command.name(), command.description(), command.startDate(), command.endDate());
		Instant now = clock.instant();
		Room room = roomRepository.add(Room.create(info, now));
		roomMemberRepository.add(RoomMember.owner(room.getId(), command.userId(), now));
		inviteRepository.add(Invite.create(room.getId(), now));
		tripPlanPort.createDefaults(room.getId());
		return new RoomCreatedView(room.getId(), room.getVersion());
	}
}
