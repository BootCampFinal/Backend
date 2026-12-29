package com.mijeong.room.domain.repository;

import com.mijeong.room.domain.model.Room;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RoomRepository {

	/** 새 회의실을 저장하고 번호가 붙은 회의실을 돌려준다. */
	Room add(Room room);

	/** 회의실을 잠근 뒤에 쓴다. 버전은 {@link #raiseVersion}으로 올린다. */
	void update(Room room);

	Optional<Room> findById(long roomId);

	/** 최근에 바뀐 순서. */
	List<Room> findAllRecentFirst(Collection<Long> roomIds);

	/** 트랜잭션이 끝날 때까지 이 회의실 줄을 잠근다. 다른 요청이 잠갔으면 기다린다. 없는 회의실이면 false를 돌려준다. */
	boolean lock(long roomId);

	/** 일행, 초대 링크, 권한 요청도 DB가 함께 지운다. */
	void delete(long roomId);

	/** 버전을 1 올리고 새 버전을 돌려준다. */
	long raiseVersion(long roomId, Instant now);
}
