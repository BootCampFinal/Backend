package com.mijeong.trip.domain.repository;

import com.mijeong.trip.domain.model.Folder;
import java.time.Instant;
import java.util.List;

/** 조회는 지우지 않은 폴더만 돌려준다. */
public interface FolderRepository {

	/** 새 번호를 돌려준다. */
	long add(Folder folder);

	/** 이름과 바뀐 때만 저장한다. */
	void rename(Folder folder);

	/** 삭제 기록을 달아 숨긴다. */
	void hide(long folderId, long deletionId, Instant now);

	/** 숨긴 폴더를 다시 보이게 한다. */
	void restore(long folderId, Instant now);

	/** 만든 순서. 기본 폴더가 맨 앞이다. */
	List<Folder> findAllByRoomId(long roomId);

	/** 숨긴 것까지 정말로 지운다. 회의실을 지울 때만 쓴다. */
	void deleteAllByRoomId(long roomId);
}
