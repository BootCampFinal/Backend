package com.mijeong.trip.domain.repository;

import com.mijeong.trip.domain.model.Deletion;

public interface DeletionRepository {

	/** 새 번호를 돌려준다. */
	long add(Deletion deletion);

	/** 지우는 폴더에서 옮길 후보지를 적는다. 되돌릴 때 원래 폴더로 보낸다. 옮기기 전에 부른다. */
	void addMovedPlaces(long deletionId, long folderId);

	/** 숨긴 것까지 정말로 지운다. 회의실을 지울 때만 쓴다. */
	void deleteAllByRoomId(long roomId);
}
