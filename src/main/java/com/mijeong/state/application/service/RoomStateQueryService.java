package com.mijeong.state.application.service;

import com.mijeong.realtime.application.usecase.PresenceQueryUseCase;
import com.mijeong.room.application.usecase.RoomDetailView;
import com.mijeong.room.application.usecase.RoomDetailView.EditRequestView;
import com.mijeong.room.application.usecase.RoomDetailView.MemberView;
import com.mijeong.room.application.usecase.RoomDetailView.MyEditRequestView;
import com.mijeong.room.application.usecase.RoomQueryUseCase;
import com.mijeong.state.application.usecase.RoomStateQueryUseCase;
import com.mijeong.state.application.usecase.RoomStateView;
import com.mijeong.state.application.usecase.RoomStateView.StateEditRequest;
import com.mijeong.state.application.usecase.RoomStateView.StateMember;
import com.mijeong.state.application.usecase.RoomStateView.StateMyEditRequest;
import com.mijeong.state.application.usecase.RoomStateView.StatePlace;
import com.mijeong.state.application.usecase.RoomStateView.StatePlanItem;
import com.mijeong.state.application.usecase.RoomStateView.StateRoom;
import com.mijeong.trip.application.usecase.TripPlanQueryUseCase;
import com.mijeong.trip.application.usecase.TripPlanView;
import com.mijeong.trip.application.usecase.TripPlanView.PlaceView;
import com.mijeong.trip.application.usecase.TripPlanView.PlanItemView;
import com.mijeong.user.application.usecase.UserQueryUseCase;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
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
	private static final DateTimeFormatter START_TIME = DateTimeFormatter.ofPattern("HH:mm");

	private final RoomQueryUseCase roomQueryUseCase;
	private final TripPlanQueryUseCase tripPlanQueryUseCase;
	private final UserQueryUseCase userQueryUseCase;
	private final PresenceQueryUseCase presenceQueryUseCase;

	/** 나누어 읽는 동안 다른 사람이 고쳐도 버전과 내용이 같은 순간의 값이 되게 한다. */
	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public RoomStateView getState(long roomId, long userId, @Nullable Long since) {
		// 일행인지는 여기서 확인된다
		long version = roomQueryUseCase.getVersion(roomId, userId);
		List<Long> onlineMemberIds = presenceQueryUseCase.getOnlineMemberIds(roomId);
		if (since != null && since == version) {
			return RoomStateView.unchanged(version, onlineMemberIds);
		}
		RoomDetailView room = roomQueryUseCase.getDetail(roomId, userId);
		TripPlanView plan = tripPlanQueryUseCase.getPlan(roomId);
		Map<Long, String> nicknames = getNicknames(room.members(), plan);
		return new RoomStateView(true, room.version(), onlineMemberIds, room.myMemberId(), toStateRoom(room),
				toStateMembers(room.members(), nicknames), toStateEditRequests(room.editRequests()),
				toStateMyEditRequest(room.myEditRequest()), plan.folders(), plan.tags(), toStatePlaces(plan.places(), nicknames), toStatePlanItems(plan.planItems(), nicknames));
	}

	/** 담은 사람은 나갔거나 내보내져 일행에 없을 수 있다 (T-26). */
	private Map<Long, String> getNicknames(List<MemberView> members, TripPlanView plan) {
		return userQueryUseCase.getNicknames(Stream.of(members.stream().map(MemberView::userId),
				plan.places().stream().map(PlaceView::createdBy),
				plan.planItems().stream().map(PlanItemView::createdBy))
				.flatMap(Function.identity()).collect(Collectors.toSet()));
	}

	private static List<StateMember> toStateMembers(List<MemberView> members, Map<Long, String> nicknames) {
		return members.stream()
				.map(member -> new StateMember(member.id(), nicknames.get(member.userId()), member.role(), ACTIVE))
				.toList();
	}

	private static List<StateEditRequest> toStateEditRequests(List<EditRequestView> requests) {
		return requests.stream()
				.map(request -> new StateEditRequest(request.id(), request.memberId(), request.createdAt()))
				.toList();
	}

	private static @Nullable StateMyEditRequest toStateMyEditRequest(@Nullable MyEditRequestView request) {
		return request == null ? null : new StateMyEditRequest(request.id(), request.status());
	}

	private static List<StatePlace> toStatePlaces(List<PlaceView> places, Map<Long, String> nicknames) {
		return places.stream()
				.map(place -> new StatePlace(place.id(), place.folderId(), place.tagId(), place.name(), place.address(),
						place.latitude().doubleValue(), place.longitude().doubleValue(), place.description(),
						place.source(), place.publicPlaceId(), nicknames.get(place.createdBy())))
				.toList();
	}

	private static List<StatePlanItem> toStatePlanItems(List<PlanItemView> items, Map<Long, String> nicknames) {
		return items.stream()
				.map(item -> new StatePlanItem(item.id(), item.placeId(), item.dayNumber(), item.position(),
						item.startTime() == null ? null : item.startTime().format(START_TIME), item.memo(),
						nicknames.get(item.createdBy())))
				.toList();
	}

	private static StateRoom toStateRoom(RoomDetailView room) {
		return new StateRoom(room.id(), room.name(), room.description(), room.country(), room.startDate(),
				room.endDate(), room.departure(), room.destination(), room.transport(), room.linkRole());
	}
}
