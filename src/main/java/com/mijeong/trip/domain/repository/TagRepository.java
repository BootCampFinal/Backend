package com.mijeong.trip.domain.repository;

import com.mijeong.trip.domain.model.Tag;
import java.util.List;

public interface TagRepository {

	void addAll(List<Tag> tags);

	/** 새 번호를 돌려준다. */
	long add(Tag tag);

	/** 같은 이름인지는 DB가 겹침을 막는 기준(대소문자 구분 없음)으로 본다. */
	boolean existsByName(long roomId, String name);

	/** 정말로 지운다. 이 태그를 단 후보지가 남아 있으면 안 된다. */
	void delete(long tagId);

	/** 만든 순서. */
	List<Tag> findAllByRoomId(long roomId);

	/** 숨긴 것까지 정말로 지운다. 회의실을 지울 때만 쓴다. */
	void deleteAllByRoomId(long roomId);
}
