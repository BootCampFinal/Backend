package com.mijeong.history.application.usecase;

import com.mijeong.history.application.command.RecordChangeCommand;

public interface ChangeCommandUseCase {

	/** 내용을 바꾸는 트랜잭션 안에서, 회의실을 잠근 뒤에 부른다. 트랜잭션 없이 부르면 오류가 난다. */
	void record(RecordChangeCommand command);

	/** 회의실을 지우는 트랜잭션에서 그 회의실의 기록을 지운다 (P-19). */
	void deleteAll(long roomId);
}
