package com.mijeong.room.domain.model;

public enum RoomRole {

	OWNER,
	EDITOR,
	VIEWER;

	public boolean canEdit() {
		return this != VIEWER;
	}
}
