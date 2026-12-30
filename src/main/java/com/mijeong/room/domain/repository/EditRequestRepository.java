package com.mijeong.room.domain.repository;

import com.mijeong.room.domain.model.EditRequest;
import java.util.List;
import java.util.Optional;

public interface EditRequestRepository {

	/** 새 번호를 돌려준다. */
	long add(EditRequest request);

	/** 상태와 답한 때만 저장한다. */
	void update(EditRequest request);

	/** 다른 회의실의 요청은 없는 것과 같다. */
	Optional<EditRequest> find(long roomId, long requestId);

	/** 이 일행이 답을 기다리는 요청. 하나뿐이다 (T-25). */
	Optional<EditRequest> findPending(long roomId, long memberId);

	/** 이 일행이 가장 나중에 보낸 요청. 상태는 가리지 않는다. */
	Optional<EditRequest> findLatest(long roomId, long memberId);

	/** 답을 기다리는 요청 모두. 먼저 요청한 순서. */
	List<EditRequest> findAllPending(long roomId);
}
