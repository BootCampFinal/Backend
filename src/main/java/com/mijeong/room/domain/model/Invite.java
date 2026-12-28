package com.mijeong.room.domain.model;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.jspecify.annotations.Nullable;

/** 초대 링크. 코드를 아는 사람은 누구나 들어올 수 있으므로 추측할 수 없게 만든다. */
public record Invite(long roomId, String code, Instant expiresAt, @Nullable Instant revokedAt, Instant createdAt) {

	private static final Duration LIFETIME = Duration.ofDays(7);
	/** 주소에 넣을 수 있는 글자 32자가 된다. */
	private static final int CODE_BYTES = 24;
	private static final SecureRandom RANDOM = new SecureRandom();

	public static Invite create(long roomId, Instant now) {
		byte[] bytes = new byte[CODE_BYTES];
		RANDOM.nextBytes(bytes);
		String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		return new Invite(roomId, code, now.plus(LIFETIME), null, now);
	}

	/** 새 링크로 바뀌지 않았고 7일이 지나지 않았다. 정확히 7일이면 만료다. */
	public boolean isUsable(Instant now) {
		return revokedAt == null && now.isBefore(expiresAt);
	}

	public void requireUsable(Instant now) {
		if (!isUsable(now)) {
			throw new BusinessException(ErrorCode.INVITE_EXPIRED);
		}
	}

	/** 코드가 로그에 찍히지 않게 한다. */
	@Override
	public String toString() {
		return "Invite[roomId=" + roomId + "]";
	}
}
