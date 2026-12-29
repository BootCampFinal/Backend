package com.mijeong.trip.domain.repository;

import com.mijeong.trip.domain.model.Deletion;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface DeletionRepository {

	/** 새 번호를 돌려준다. */
	long add(Deletion deletion);

	/** 다른 회의실의 삭제 기록은 없는 것과 같다. */
	Optional<Deletion> find(long roomId, long deletionId);

	void markUndone(long deletionId, Instant now);
}
