package com.mijeong.trip.domain.repository;

import com.mijeong.trip.domain.model.Tag;
import java.util.List;

public interface TagRepository {

	void addAll(List<Tag> tags);

	/** 만든 순서. */
	List<Tag> findAllByRoomId(long roomId);
}
