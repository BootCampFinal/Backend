package com.mijeong.trip.domain.repository;

import com.mijeong.trip.domain.model.PlanItem;
import java.time.Instant;
import java.util.List;

/** 조회는 빼지 않은 항목만 돌려준다. */
public interface ItineraryRepository {

	/** 새 번호를 돌려준다. */
	long add(PlanItem item);

	/** 날과 순서, 바뀐 때만 저장한다. */
	void updatePositions(List<PlanItem> items);

	/** 시작 시각과 메모, 바뀐 때만 저장한다. */
	void updateNotes(PlanItem item);

	/** 삭제 기록을 달아 숨긴다. 되돌릴 때 쓰도록 날과 순서는 그대로 둔다. */
	void hide(long itemId, long deletionId, Instant now);

	/** 그 후보지의 항목을 같은 삭제 기록으로 숨긴다. 전에 뺀 항목의 기록은 바꾸지 않는다. */
	void hideByPlace(long placeId, long deletionId, Instant now);

	/** 그 삭제 기록으로 숨긴 항목. 일차와 그 안의 순서대로. */
	List<PlanItem> findHidden(long deletionId);

	/** 이 삭제보다 뒤에 지워 아직 되돌리지 않은 항목. 삭제한 순서대로 묶고, 묶음 안은 일차와 순서대로. */
	List<List<PlanItem>> findHiddenAfter(long roomId, long deletionId);

	/** 그 삭제 기록으로 숨긴 항목을 모두 다시 보이게 한다. */
	void restore(List<Long> itemIds, Instant now);

	/** 일차와 그 안의 순서대로. 날짜 미정 칸은 맨 뒤다. */
	List<PlanItem> findAllByRoomId(long roomId);
}
