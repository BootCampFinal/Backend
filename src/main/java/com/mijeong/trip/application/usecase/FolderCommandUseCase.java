package com.mijeong.trip.application.usecase;

import org.jspecify.annotations.Nullable;

public interface FolderCommandUseCase {

	/** 폴더를 만든다 (API-28). */
	AddedView createFolder(long roomId, long userId, @Nullable String name);

	/** 폴더의 이름을 바꾼다 (API-29). 기본 폴더도 바꿀 수 있다. */
	FolderRenamedView renameFolder(long roomId, long userId, long folderId, @Nullable String name);

	/** 폴더를 숨기고 든 후보지는 기본 폴더로 옮긴다 (API-30). 기본 폴더면 CONFLICT를 던진다. */
	RemovedView deleteFolder(long roomId, long userId, long folderId);
}
