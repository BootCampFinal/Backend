package com.mijeong.trip.domain.model;

/** 숨겨서 지우고 되돌릴 수 있는 것. */
public enum DeletionTarget {
	/** 후보지 */
	PLACE,
	/** 일정 항목 */
	PLAN_ITEM,
	/** 폴더 */
	FOLDER
}
