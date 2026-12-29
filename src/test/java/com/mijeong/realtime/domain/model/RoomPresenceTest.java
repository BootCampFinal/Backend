package com.mijeong.realtime.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RoomPresenceTest {

	private final RoomPresence room = new RoomPresence();

	@Test
	void t80_같은_사람의_두_창은_한_명이고_둘_다_닫아야_빠진다() {
		assertThat(room.enter("영희-1", 2)).isTrue();
		assertThat(room.enter("영희-2", 2)).isFalse();
		assertThat(room.enter("철수-1", 1)).isTrue();
		assertThat(room.onlineMemberIds()).containsExactly(1L, 2L);

		assertThat(room.leave("영희-1")).isFalse();
		assertThat(room.onlineMemberIds()).containsExactly(1L, 2L);
		assertThat(room.leave("영희-2")).isTrue();
		assertThat(room.leave("영희-2")).isFalse();
		assertThat(room.onlineMemberIds()).containsExactly(1L);
	}

	@Test
	void 늦게_알려진_옛_버전으로_되돌아가지_않는다() {
		room.raiseVersion(5);
		room.raiseVersion(4);

		assertThat(room.version()).isEqualTo(5);
	}
}
