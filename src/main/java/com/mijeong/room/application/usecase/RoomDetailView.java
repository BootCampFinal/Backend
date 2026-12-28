package com.mijeong.room.application.usecase;

import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** 회의실과 참여 중인 일행. 닉네임은 user가 안다. */
public record RoomDetailView(long id, String name, @Nullable String description, String country,
		@Nullable LocalDate startDate, @Nullable LocalDate endDate, String linkRole, long version, long myMemberId,
		List<MemberView> members) {

	public record MemberView(long id, long userId, String role) {
	}
}
