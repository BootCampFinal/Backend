package com.mijeong.trip.domain.repository;

import com.mijeong.trip.domain.model.Folder;
import java.util.List;

/** 조회는 지우지 않은 폴더만 돌려준다. */
public interface FolderRepository {

	/** 새 번호를 돌려준다. */
	long add(Folder folder);

	/** 이름과 바뀐 때만 저장한다. */
	void rename(Folder folder);

	/** 만든 순서. 기본 폴더가 맨 앞이다. */
	List<Folder> findAllByRoomId(long roomId);
}
