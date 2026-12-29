package com.mijeong.room.domain.model;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * 뷰어의 편집 권한 요청. 저장하기 전에는 id가 없다.
 *
 * @param decidedAt 답을 받았거나 취소된 때. 기다리는 중이면 없다
 */
public record EditRequest(@Nullable Long id, long roomId, long memberId, EditRequestStatus status, Instant createdAt,
		@Nullable Instant decidedAt) {

	public static EditRequest create(long roomId, long memberId, Instant now) {
		return new EditRequest(null, roomId, memberId, EditRequestStatus.PENDING, now, null);
	}

	/** 이미 끝난 요청이면 CONFLICT를 던진다. */
	public EditRequest decide(boolean approve, Instant now) {
		if (status != EditRequestStatus.PENDING) {
			throw alreadyDecided();
		}
		return new EditRequest(id, roomId, memberId, approve ? EditRequestStatus.APPROVED : EditRequestStatus.REJECTED,
				createdAt, now);
	}

	/** 기다리던 사람이 회의실에 더 없다. 거절한 것과 구분한다. */
	public EditRequest cancel(Instant now) {
		return new EditRequest(id, roomId, memberId, EditRequestStatus.CANCELED, createdAt, now);
	}

	public static BusinessException alreadyDecided() {
		return new BusinessException(ErrorCode.CONFLICT, "이미 끝난 요청입니다.");
	}
}
