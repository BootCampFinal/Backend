package com.mijeong.room.application.service;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.room.domain.model.RoomMember;
import com.mijeong.room.domain.model.RoomRole;
import com.mijeong.room.domain.repository.RoomMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 일행인지, 권한이 맞는지는 여기서만 확인한다. */
@Component
@RequiredArgsConstructor
class RoomAccess {

	private final RoomMemberRepository roomMemberRepository;

	/** 남의 회의실이 있다는 것도 알 수 없게, 없는 회의실과 같은 오류를 던진다. */
	RoomMember requireMember(long roomId, long userId) {
		return roomMemberRepository.find(roomId, userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}

	boolean isMember(long roomId, long userId) {
		return roomMemberRepository.find(roomId, userId).isPresent();
	}

	void requireOwner(long roomId, long userId) {
		if (requireMember(roomId, userId).role() != RoomRole.OWNER) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
	}

	RoomMember requireViewer(long roomId, long userId) {
		RoomMember member = requireMember(roomId, userId);
		if (member.role() != RoomRole.VIEWER) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		return member;
	}

	void requireEditor(long roomId, long userId) {
		if (!requireMember(roomId, userId).role().canEdit()) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
	}
}
