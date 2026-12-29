package com.mijeong.room.domain.model;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.FieldError;
import java.util.List;
import org.jspecify.annotations.Nullable;

public enum RoomRole {

	OWNER,
	EDITOR,
	VIEWER;

	/** 초대 링크나 일행에게 정해 줄 수 있는 권한. 방장은 줄 수 없다. */
	public static RoomRole ofAssignable(@Nullable String text) {
		for (RoomRole role : List.of(EDITOR, VIEWER)) {
			if (role.name().equals(text)) {
				return role;
			}
		}
		throw BusinessException.invalidInput(List.of(new FieldError("role", "편집자나 뷰어 중에서 골라 주세요.")));
	}

	public boolean canEdit() {
		return this != VIEWER;
	}
}
