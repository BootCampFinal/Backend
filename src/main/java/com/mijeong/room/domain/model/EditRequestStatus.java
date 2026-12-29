package com.mijeong.room.domain.model;

public enum EditRequestStatus {

	/** 방장의 답을 기다린다. */
	PENDING,
	APPROVED,
	REJECTED,
	/** 답을 기다리다 나가거나 내보내졌다. */
	CANCELED
}
