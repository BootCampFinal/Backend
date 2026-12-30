package com.mijeong.trip.domain.repository;

import com.mijeong.trip.domain.model.Place;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** 조회는 지우지 않은 후보지만 돌려준다. */
public interface PlaceRepository {

	/** 새 번호를 돌려준다. */
	long add(Place place);

	/** 고칠 수 있는 칸(이름, 설명, 태그, 폴더, 위치)을 저장한다. */
	void update(Place place);

	/** 다른 회의실의 후보지와 지운 후보지는 없는 것과 같다. */
	Optional<Place> find(long roomId, long placeId);

	/** 삭제 기록을 달아 숨긴다. */
	void hide(long placeId, long deletionId, Instant now);

	/** 그 삭제 기록으로 숨긴 후보지. */
	List<Place> findHidden(long deletionId);

	/** 숨긴 것을 다시 보이게 하고 받은 폴더에 넣는다. */
	void restore(long placeId, long folderId, Instant now);

	/** 한 폴더의 후보지를 숨긴 것까지 모두 다른 폴더로 넣는다. */
	void moveAllToFolder(long fromFolderId, long toFolderId, Instant now);

	/** 담은 순서. */
	List<Place> findAllByRoomId(long roomId);

	/** 다른 회의실의 후보지는 없는 것과 같다. */
	boolean existsInRoom(long roomId, long placeId);

	/** 받은 공공 자료 번호 가운데 이 회의실에 이미 담은 것. */
	Set<Long> findAddedPublicPlaceIds(long roomId, Collection<Long> publicPlaceIds);

	/** 태그를 바꾼다. 태그를 지울 수 있도록 숨긴 후보지까지 모두 바꾼다 (T-63). */
	void changeTag(long fromTagId, long toTagId, Instant now);

	/** 숨긴 것까지 정말로 지운다. 회의실을 지울 때만 쓴다. */
	void deleteAllByRoomId(long roomId);
}
