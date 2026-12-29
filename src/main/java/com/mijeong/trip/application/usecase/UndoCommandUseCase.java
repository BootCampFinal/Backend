package com.mijeong.trip.application.usecase;

public interface UndoCommandUseCase {

	/** 내가 지운 후보지, 폴더, 일정 항목을 되돌린다 (API-35). */
	UndoneView undo(long roomId, long userId, long undoId);
}
