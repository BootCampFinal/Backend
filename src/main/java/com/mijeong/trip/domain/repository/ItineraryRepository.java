package com.mijeong.trip.domain.repository;

import com.mijeong.trip.domain.model.PlanItem;
import java.util.List;

/** 조회는 빼지 않은 항목만 돌려준다. */
public interface ItineraryRepository {

	/** 새 번호를 돌려준다. */
	long add(PlanItem item);

	/** 날과 순서, 바뀐 때만 저장한다. */
	void updatePositions(List<PlanItem> items);

	/** 일차와 그 안의 순서대로. 날짜 미정 칸은 맨 뒤다. */
	List<PlanItem> findAllByRoomId(long roomId);
}
