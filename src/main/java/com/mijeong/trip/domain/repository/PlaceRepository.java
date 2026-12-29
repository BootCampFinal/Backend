package com.mijeong.trip.domain.repository;

import com.mijeong.trip.domain.model.Place;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/** 조회는 지우지 않은 후보지만 돌려준다. */
public interface PlaceRepository {

	/** 새 번호를 돌려준다. */
	long add(Place place);

	/** 삭제 기록을 달아 숨긴다. */
	void hide(long placeId, long deletionId, Instant now);

	/** 담은 순서. */
	List<Place> findAllByRoomId(long roomId);

	/** 다른 회의실의 후보지는 없는 것과 같다. */
	boolean existsInRoom(long roomId, long placeId);

	/** 받은 공공 자료 번호 가운데 이 회의실에 이미 담은 것. */
	Set<Long> findAddedPublicPlaceIds(long roomId, Collection<Long> publicPlaceIds);

	/** 폴더에 든 후보지를 다른 폴더로 옮긴다. 지운 후보지는 그대로 둔다. */
	void moveFolder(long fromFolderId, long toFolderId, Instant now);

	/** 태그를 바꾼다. 태그를 지울 수 있도록 숨긴 후보지까지 모두 바꾼다 (T-63). */
	void changeTag(long fromTagId, long toTagId, Instant now);
}
