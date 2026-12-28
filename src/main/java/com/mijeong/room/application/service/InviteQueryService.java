package com.mijeong.room.application.service;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.room.application.usecase.InvitePreviewView;
import com.mijeong.room.application.usecase.InviteQueryUseCase;
import com.mijeong.room.application.usecase.InviteView;
import com.mijeong.room.domain.model.Invite;
import com.mijeong.room.domain.model.Room;
import com.mijeong.room.domain.repository.InviteRepository;
import com.mijeong.room.domain.repository.RoomRepository;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class InviteQueryService implements InviteQueryUseCase {

	private final RoomRepository roomRepository;
	private final InviteRepository inviteRepository;
	private final RoomAccess roomAccess;
	private final Clock clock;

	@Override
	public InviteView getInvite(long roomId, long userId) {
		roomAccess.requireMember(roomId, userId);
		String linkRole = getRoom(roomId).getLinkRole().name();
		Instant now = clock.instant();
		return inviteRepository.findLatest(roomId)
				.filter(invite -> invite.isUsable(now))
				.map(invite -> new InviteView(invite.code(), false, linkRole))
				.orElseGet(() -> new InviteView(null, true, linkRole));
	}

	@Override
	public InvitePreviewView preview(String code, @Nullable Long userId) {
		Invite invite = inviteRepository.findByCode(code)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
		if (userId == null || !roomAccess.isMember(invite.roomId(), userId)) {
			invite.requireUsable(clock.instant());
		}
		return new InvitePreviewView(getRoom(invite.roomId()).getInfo().name());
	}

	private Room getRoom(long roomId) {
		return roomRepository.findById(roomId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}
}
