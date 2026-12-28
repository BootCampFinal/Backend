package com.mijeong.state.application.service;

import com.mijeong.room.application.usecase.RoomDetailView;
import com.mijeong.room.application.usecase.RoomDetailView.MemberView;
import com.mijeong.room.application.usecase.RoomQueryUseCase;
import com.mijeong.state.application.usecase.RoomStateQueryUseCase;
import com.mijeong.state.application.usecase.RoomStateView;
import com.mijeong.state.application.usecase.RoomStateView.StateMember;
import com.mijeong.state.application.usecase.RoomStateView.StateRoom;
import com.mijeong.trip.application.usecase.TripPlanQueryUseCase;
import com.mijeong.trip.application.usecase.TripPlanView;
import com.mijeong.user.application.usecase.UserQueryUseCase;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 여러 기능의 조회를 모으기만 한다. */
@Service
@RequiredArgsConstructor
class RoomStateQueryService implements RoomStateQueryUseCase {

	/** members에는 참여 중인 사람만 들어 있다. */
	private static final String ACTIVE = "ACTIVE";

	private final RoomQueryUseCase roomQueryUseCase;
	private final TripPlanQueryUseCase tripPlanQueryUseCase;
	private final UserQueryUseCase userQueryUseCase;

	/** 나누어 읽는 동안 다른 사람이 고쳐도 버전과 내용이 같은 순간의 값이 되게 한다. */
	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public RoomStateView getState(long roomId, long userId, @Nullable Long since) {
		// 일행인지는 여기서 확인된다
		long version = roomQueryUseCase.getVersion(roomId, userId);
		// 한계: 접속한 사람, 편집 권한 요청, 후보지, 일정은 그 기능의 이슈에서 채운다
		List<Long> onlineMemberIds = List.of();
		if (since != null && since == version) {
			return RoomStateView.unchanged(version, onlineMemberIds);
		}
		RoomDetailView room = roomQueryUseCase.getDetail(roomId, userId);
		TripPlanView plan = tripPlanQueryUseCase.getPlan(roomId);
		return new RoomStateView(true, room.version(), onlineMemberIds, room.myMemberId(), toStateRoom(room),
				toStateMembers(room.members()), List.of(), plan.folders(), plan.tags(), List.of(), List.of());
	}

	private List<StateMember> toStateMembers(List<MemberView> members) {
		Map<Long, String> nicknames = userQueryUseCase
				.getNicknames(members.stream().map(MemberView::userId).toList());
		return members.stream()
				.map(member -> new StateMember(member.id(), nicknames.get(member.userId()), member.role(), ACTIVE))
				.toList();
	}

	private static StateRoom toStateRoom(RoomDetailView room) {
		return new StateRoom(room.id(), room.name(), room.description(), room.country(), room.startDate(),
				room.endDate(), room.linkRole());
	}
}
