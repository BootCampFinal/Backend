package com.mijeong.room.domain.repository;

import com.mijeong.room.domain.model.Invite;
import java.util.Optional;

public interface InviteRepository {

	void add(Invite invite);

	/** 회의실을 잠그기 전에 쓴다. 회의실 번호만 읽는다. */
	Optional<Long> findRoomId(String code);

	Optional<Invite> findByCode(String code);

	/** 가장 최근에 만든 링크. */
	Optional<Invite> findLatest(long roomId);
}
