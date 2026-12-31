package com.mijeong.room.application.service;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.room.application.usecase.MyRoomsView;
import com.mijeong.room.application.usecase.MyRoomsView.MyRoomView;
import com.mijeong.room.application.usecase.RoomDetailView;
import com.mijeong.room.application.usecase.RoomDetailView.EditRequestView;
import com.mijeong.room.application.usecase.RoomDetailView.MemberView;
import com.mijeong.room.application.usecase.RoomDetailView.MyEditRequestView;
import com.mijeong.room.application.usecase.RoomQueryUseCase;
import com.mijeong.room.domain.model.EditRequestStatus;
import com.mijeong.room.domain.model.Journey;
import com.mijeong.room.domain.model.Room;
import com.mijeong.room.domain.model.RoomInfo;
import com.mijeong.room.domain.model.RoomMember;
import com.mijeong.room.domain.model.RoomRole;
import com.mijeong.room.domain.repository.EditRequestRepository;
import com.mijeong.room.domain.repository.RoomMemberRepository;
import com.mijeong.room.domain.repository.RoomRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class RoomQueryService implements RoomQueryUseCase {

	private final RoomRepository roomRepository;
	private final RoomMemberRepository roomMemberRepository;
	private final EditRequestRepository editRequestRepository;
	private final RoomAccess roomAccess;

	@Override
	public MyRoomsView getMyRooms(long userId) {
		Map<Long, RoomRole> roles = roomMemberRepository.findAllByUserId(userId).stream()
				.collect(Collectors.toMap(RoomMember::roomId, RoomMember::role));
		Map<Long, Integer> memberCounts = roomMemberRepository.countByRoomIds(roles.keySet());
		return new MyRoomsView(roomRepository.findAllRecentFirst(roles.keySet()).stream()
				.map(room -> toMyRoomView(room, roles.get(room.getId()), memberCounts.get(room.getId())))
				.toList());
	}

	@Override
	public long getVersion(long roomId, long userId) {
		roomAccess.requireMember(roomId, userId);
		return getRoom(roomId).getVersion();
	}

	@Override
	public long getMemberId(long roomId, long userId) {
		return roomAccess.requireMember(roomId, userId).id();
	}

	@Override
	public Map<Long, Long> getMemberIds(long roomId) {
		return roomMemberRepository.findAllIncludingEnded(roomId).stream()
				.collect(Collectors.toMap(RoomMember::userId, RoomMember::id));
	}

	@Override
	public RoomDetailView getDetail(long roomId, long userId) {
		RoomMember me = roomAccess.requireMember(roomId, userId);
		Room room = getRoom(roomId);
		RoomInfo info = room.getInfo();
		Journey journey = room.getJourney();
		List<MemberView> members = roomMemberRepository.findAllByRoomId(roomId).stream()
				.map(member -> new MemberView(member.id(), member.userId(), member.role().name()))
				.toList();
		return new RoomDetailView(room.getId(), info.name(), info.description(), room.getCountry(), info.startDate(),
				info.endDate(), journey.departure(), journey.destination(), journey.transportName(),
				room.getLinkRole().name(), room.getVersion(), me.id(), members, findEditRequests(me),
				findMyEditRequest(me));
	}

	private List<EditRequestView> findEditRequests(RoomMember me) {
		if (me.role() != RoomRole.OWNER) {
			return List.of();
		}
		return editRequestRepository.findAllPending(me.roomId()).stream()
				.map(request -> new EditRequestView(request.id(), request.memberId(), request.createdAt()))
				.toList();
	}

	/** 허용된 요청과 나가면서 취소된 요청은 알릴 것이 없다. */
	private @Nullable MyEditRequestView findMyEditRequest(RoomMember me) {
		if (me.role() != RoomRole.VIEWER) {
			return null;
		}
		return editRequestRepository.findLatest(me.roomId(), me.id())
				.filter(request -> request.status() == EditRequestStatus.PENDING
						|| request.status() == EditRequestStatus.REJECTED)
				.map(request -> new MyEditRequestView(request.id(), request.status().name()))
				.orElse(null);
	}

	@Override
	public void requireEditor(long roomId, long userId) {
		roomAccess.requireEditor(roomId, userId);
	}

	private Room getRoom(long roomId) {
		return roomRepository.findById(roomId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}

	private static MyRoomView toMyRoomView(Room room, RoomRole myRole, int memberCount) {
		RoomInfo info = room.getInfo();
		Journey journey = room.getJourney();
		return new MyRoomView(room.getId(), info.name(), info.startDate(), info.endDate(), journey.departure(),
				journey.destination(), journey.transportName(), memberCount, myRole.name(), room.getUpdatedAt());
	}
}
