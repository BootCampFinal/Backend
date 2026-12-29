package com.mijeong.room.application.service;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.global.error.FieldError;
import com.mijeong.room.application.command.ChangeMemberRoleCommand;
import com.mijeong.room.application.command.DecideEditRequestCommand;
import com.mijeong.room.application.usecase.EditRequestChangedView;
import com.mijeong.room.application.usecase.MemberCommandUseCase;
import com.mijeong.room.application.usecase.MemberRemovedView;
import com.mijeong.room.application.usecase.MemberRoleChangedView;
import com.mijeong.room.application.usecase.RoomEditUseCase;
import com.mijeong.room.domain.event.MemberLeftEvent;
import com.mijeong.room.domain.model.EditRequest;
import com.mijeong.room.domain.model.Invite;
import com.mijeong.room.domain.model.RoomMember;
import com.mijeong.room.domain.model.RoomRole;
import com.mijeong.room.domain.repository.EditRequestRepository;
import com.mijeong.room.domain.repository.InviteRepository;
import com.mijeong.room.domain.repository.RoomMemberRepository;
import com.mijeong.room.domain.repository.RoomRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 모두 회의실을 먼저 잠근다. 같은 요청에 동시에 답하거나 두 번 요청해도 하나만 된다. */
@Service
@RequiredArgsConstructor
@Transactional
class MemberCommandService implements MemberCommandUseCase {

	private final RoomRepository roomRepository;
	private final RoomMemberRepository roomMemberRepository;
	private final EditRequestRepository editRequestRepository;
	private final InviteRepository inviteRepository;
	private final RoomAccess roomAccess;
	private final RoomEditUseCase roomEditUseCase;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	@Override
	public EditRequestChangedView requestEdit(long roomId, long userId) {
		roomRepository.lock(roomId);
		long memberId = roomAccess.requireViewer(roomId, userId).id();
		if (editRequestRepository.findPending(roomId, memberId).isPresent()) {
			throw new BusinessException(ErrorCode.CONFLICT, "방장의 답을 기다리고 있습니다.");
		}
		long requestId = editRequestRepository.add(EditRequest.create(roomId, memberId, clock.instant()));
		return new EditRequestChangedView(requestId, roomEditUseCase.raiseVersion(roomId));
	}

	@Override
	public EditRequestChangedView decideEditRequest(DecideEditRequestCommand command) {
		long roomId = command.roomId();
		roomRepository.lock(roomId);
		roomAccess.requireOwner(roomId, command.userId());
		if (command.approve() == null) {
			throw BusinessException.invalidInput(List.of(new FieldError("approve", "허용할지 거절할지 골라 주세요.")));
		}
		EditRequest request = editRequestRepository.find(roomId, command.requestId())
				.orElseThrow(MemberCommandService::notFound);
		editRequestRepository.update(request.decide(command.approve(), clock.instant()));
		if (command.approve()) {
			// 요청을 허용하면 편집자가 된다 (P-08). 참여 중이 아니면 끝난 요청이다
			RoomMember member = roomMemberRepository.findById(roomId, request.memberId())
					.orElseThrow(EditRequest::alreadyDecided);
			roomMemberRepository.updateRole(member.changeRole(RoomRole.EDITOR));
		}
		return new EditRequestChangedView(command.requestId(), roomEditUseCase.raiseVersion(roomId));
	}

	@Override
	public MemberRoleChangedView changeRole(ChangeMemberRoleCommand command) {
		long roomId = command.roomId();
		roomRepository.lock(roomId);
		roomAccess.requireOwner(roomId, command.userId());
		RoomRole role = RoomRole.ofAssignable(command.role());
		RoomMember member = roomMemberRepository.findById(roomId, command.memberId())
				.orElseThrow(MemberCommandService::notFound);
		RoomMember changed = member.changeRole(role);
		if (member.role() == role) {
			long version = roomRepository.findById(roomId).orElseThrow(MemberCommandService::notFound).getVersion();
			return new MemberRoleChangedView(command.memberId(), version);
		}
		roomMemberRepository.updateRole(changed);
		if (role == RoomRole.EDITOR) {
			// 기다리던 요청은 허용한 것으로 끝낸다 (P-09, T-62)
			Instant now = clock.instant();
			editRequestRepository.findPending(roomId, command.memberId())
					.ifPresent(request -> editRequestRepository.update(request.decide(true, now)));
		}
		return new MemberRoleChangedView(command.memberId(), roomEditUseCase.raiseVersion(roomId));
	}

	@Override
	public MemberRemovedView remove(long roomId, long userId, long memberId) {
		roomRepository.lock(roomId);
		roomAccess.requireOwner(roomId, userId);
		RoomMember member = roomMemberRepository.findById(roomId, memberId)
				.orElseThrow(MemberCommandService::notFound);
		member.requireRemovable();
		Instant now = clock.instant();
		roomMemberRepository.remove(member, now);
		finishLeaving(roomId, memberId, now);
		// 전 링크로 다시 들어오지 못하게 만료 전이라도 바꾼다 (P-06, T-20)
		inviteRepository.replace(Invite.create(roomId, now));
		return new MemberRemovedView(memberId, roomEditUseCase.raiseVersion(roomId));
	}

	@Override
	public void leave(long roomId, long userId) {
		roomRepository.lock(roomId);
		RoomMember member = roomAccess.requireMember(roomId, userId);
		member.requireLeavable();
		Instant now = clock.instant();
		roomMemberRepository.leave(member, now);
		finishLeaving(roomId, member.id(), now);
		roomEditUseCase.raiseVersion(roomId);
	}

	/** 기다리던 요청을 취소하고 (P-07) 떠났다고 알린다. 떠난 사람에게 새 버전이 가지 않게 버전을 올리기 전에 부른다. */
	private void finishLeaving(long roomId, long memberId, Instant now) {
		editRequestRepository.findPending(roomId, memberId)
				.ifPresent(request -> editRequestRepository.update(request.cancel(now)));
		events.publishEvent(new MemberLeftEvent(roomId, memberId));
	}

	private static BusinessException notFound() {
		return new BusinessException(ErrorCode.NOT_FOUND);
	}
}
