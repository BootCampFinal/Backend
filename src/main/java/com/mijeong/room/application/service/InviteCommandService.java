package com.mijeong.room.application.service;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.room.application.command.ChangeLinkRoleCommand;
import com.mijeong.room.application.command.JoinRoomCommand;
import com.mijeong.room.application.usecase.InviteCommandUseCase;
import com.mijeong.room.application.usecase.InviteView;
import com.mijeong.room.application.usecase.JoinedRoomView;
import com.mijeong.room.application.usecase.LinkRoleChangedView;
import com.mijeong.room.application.usecase.RoomEditUseCase;
import com.mijeong.room.domain.model.Invite;
import com.mijeong.room.domain.model.Room;
import com.mijeong.room.domain.model.RoomRole;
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
@Transactional
class InviteCommandService implements InviteCommandUseCase {

	private final RoomRepository roomRepository;
	private final RoomMemberRepository roomMemberRepository;
	private final InviteRepository inviteRepository;
	private final RoomAccess roomAccess;
	private final RoomEditUseCase roomEditUseCase;
	private final Clock clock;

	@Override
	public InviteView createInvite(long roomId, long userId) {
		roomRepository.lock(roomId);
		roomAccess.requireOwner(roomId, userId);
		Instant now = clock.instant();
		if (inviteRepository.findLatest(roomId).filter(invite -> invite.isUsable(now)).isPresent()) {
			throw new BusinessException(ErrorCode.CONFLICT, "지금 링크를 아직 쓸 수 있습니다.");
		}
		Invite invite = Invite.create(roomId, now);
		inviteRepository.replace(invite);
		return new InviteView(invite.code(), false, getRoom(roomId).getLinkRole().name());
	}

	@Override
	public LinkRoleChangedView changeLinkRole(ChangeLinkRoleCommand command) {
		long roomId = command.roomId();
		roomRepository.lock(roomId);
		roomAccess.requireOwner(roomId, command.userId());

		RoomRole linkRole = RoomRole.ofAssignable(command.role());
		Room room = getRoom(roomId);
		if (room.getLinkRole() == linkRole) {
			return new LinkRoleChangedView(roomId, room.getVersion());
		}
		roomRepository.update(room.changeLinkRole(linkRole));
		return new LinkRoleChangedView(roomId, roomEditUseCase.raiseVersion(roomId));
	}

	@Override
	public JoinedRoomView join(JoinRoomCommand command) {
		// 잠그기 전에는 회의실 번호만 읽는다. 기다리는 동안 인원과 링크가 바뀔 수 있다 (T-22)
		long roomId = inviteRepository.findRoomId(command.code()).orElseThrow(InviteCommandService::notFound);
		roomRepository.lock(roomId);
		if (roomAccess.isMember(roomId, command.userId())) {
			return new JoinedRoomView(roomId);
		}

		Invite invite = inviteRepository.findByCode(command.code()).orElseThrow(InviteCommandService::notFound);
		Instant now = clock.instant();
		invite.requireUsable(now);
		int memberCount = roomMemberRepository.count(roomId);
		roomMemberRepository.join(getRoom(roomId).admit(command.userId(), memberCount, now));
		roomEditUseCase.raiseVersion(roomId);
		return new JoinedRoomView(roomId);
	}

	private Room getRoom(long roomId) {
		return roomRepository.findById(roomId).orElseThrow(InviteCommandService::notFound);
	}

	private static BusinessException notFound() {
		return new BusinessException(ErrorCode.NOT_FOUND);
	}
}
