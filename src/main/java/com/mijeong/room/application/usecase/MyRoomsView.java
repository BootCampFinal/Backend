package com.mijeong.room.application.usecase;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** 내 회의실 목록. 최근에 바뀐 순서다. */
public record MyRoomsView(List<MyRoomView> items) {

	public record MyRoomView(long id, String name, @Nullable LocalDate startDate, @Nullable LocalDate endDate,
			@Nullable String departure, @Nullable String destination, @Nullable String transport, int memberCount,
			String myRole, Instant updatedAt) {
	}
}
