package com.mijeong.room.application.usecase;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * 회의실과 참여 중인 일행. 닉네임은 user가 안다.
 *
 * @param editRequests 답을 기다리는 편집 권한 요청. 방장이 아니면 비어 있다 (X-10)
 * @param myEditRequest 뷰어인 내가 가장 나중에 보낸 요청. 기다리는 중이거나 거절된 것만 있고, 아니면 null이다
 */
public record RoomDetailView(long id, String name, @Nullable String description, String country,
		@Nullable LocalDate startDate, @Nullable LocalDate endDate, @Nullable String departure,
		@Nullable String destination, @Nullable String transport, String linkRole, long version, long myMemberId,
		List<MemberView> members, List<EditRequestView> editRequests,
		@Nullable MyEditRequestView myEditRequest) {

	public record MemberView(long id, long userId, String role) {
	}

	public record EditRequestView(long id, long memberId, Instant createdAt) {
	}

	public record MyEditRequestView(long id, String status) {
	}
}
