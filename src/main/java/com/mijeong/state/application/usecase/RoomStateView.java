package com.mijeong.state.application.usecase;

import com.mijeong.trip.application.usecase.TripPlanView.FolderView;
import com.mijeong.trip.application.usecase.TripPlanView.TagView;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** 바뀐 것이 없으면 changed, version, onlineMemberIds만 채우고 나머지는 null이다. */
public record RoomStateView(
		boolean changed,
		long version,
		List<Long> onlineMemberIds,
		@Nullable Long myMemberId,
		@Nullable StateRoom room,
		@Nullable List<StateMember> members,
		@Nullable List<StateEditRequest> editRequests,
		@Nullable StateMyEditRequest myEditRequest,
		@Nullable List<FolderView> folders,
		@Nullable List<TagView> tags,
		@Nullable List<StatePlace> places,
		@Nullable List<StatePlanItem> planItems) {

	public static RoomStateView unchanged(long version, List<Long> onlineMemberIds) {
		return new RoomStateView(false, version, onlineMemberIds, null, null, null, null, null, null, null, null,
				null);
	}

	public record StateRoom(long id, String name, @Nullable String description, String country,
			@Nullable LocalDate startDate, @Nullable LocalDate endDate, @Nullable String departure,
			@Nullable String destination, @Nullable String transport, String linkRole) {
	}

	public record StateMember(long id, String nickname, String role, String status) {
	}

	public record StateEditRequest(long id, long memberId, Instant createdAt) {
	}

	/** 뷰어인 내 요청이 PENDING이거나 REJECTED일 때만 있다. */
	public record StateMyEditRequest(long id, String status) {
	}

	public record StatePlace(long id, long folderId, long tagId, String name, @Nullable String address,
			double latitude, double longitude, @Nullable String description, String source,
			@Nullable Long publicPlaceId, String createdByNickname) {
	}

	/** startTime은 「09:30」처럼 적은 한국 시각이다. dayNumber가 null이면 날짜 미정이다. */
	public record StatePlanItem(long id, long placeId, @Nullable Integer dayNumber, int position,
			@Nullable String startTime, @Nullable String memo, String createdByNickname) {
	}
}
