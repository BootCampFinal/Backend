package com.mijeong.room.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.mijeong.room.application.command.JoinRoomCommand;
import com.mijeong.room.application.usecase.InviteView;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class InviteTest {

	private static final Instant CREATED = Instant.parse("2026-12-01T00:00:00Z");

	@Test
	void t17_t18_7일이_되기_1초_전까지_쓸_수_있고_정확히_7일이면_만료다() {
		Invite invite = Invite.create(7, CREATED);
		Instant end = CREATED.plus(Duration.ofDays(7));

		assertThat(invite.isUsable(end.minusSeconds(1))).isTrue();
		assertThat(invite.isUsable(end)).isFalse();
	}

	@Test
	void 새_링크로_바뀌었으면_7일이_안_되었어도_쓸_수_없다() {
		Invite revoked = new Invite(7, "code", CREATED.plus(Duration.ofDays(7)), CREATED, CREATED);

		assertThat(revoked.isUsable(CREATED)).isFalse();
	}

	@Test
	void 초대_코드가_글자로_찍히지_않는다() {
		assertThat(Invite.create(7, CREATED).toString()).isEqualTo("Invite[roomId=7]");
		assertThat(new InviteView("secret-code", false, "VIEWER").toString()).doesNotContain("secret-code");
		assertThat(new JoinRoomCommand(1, "secret-code").toString()).doesNotContain("secret-code");
	}
}
