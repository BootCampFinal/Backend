package com.mijeong.history.domain.repository;

import com.mijeong.history.domain.model.ChangeLog;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface ChangeLogRepository {

	void add(ChangeLog log);

	/** 새 값, 이름, 때를 바꾼다. */
	void update(ChangeLog log);

	void delete(long id);

	void deleteAllByRoomId(long roomId);

	/** 같은 것의 같은 칸에 마지막으로 적은 줄. */
	Optional<ChangeLog> findLast(long roomId, String targetType, long targetId, String field);

	/** 이 줄보다 뒤에, 같은 것이나 {@link ChangeLog#typesThatBlockMerge()}의 것을 지우거나 되돌린 기록이 있는가. */
	boolean existsRemovalAfter(ChangeLog log);

	/**
	 * 번호가 큰 것부터 가져온다.
	 *
	 * @param before 이 번호보다 작은 것만. 없으면 가장 큰 것부터
	 */
	List<ChangeLog> findRecent(long roomId, @Nullable Long before, int limit);
}
