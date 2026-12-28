package com.mijeong.room.application.command;

public record JoinRoomCommand(long userId, String code) {

	/** 코드가 로그에 찍히지 않게 한다. */
	@Override
	public String toString() {
		return "JoinRoomCommand[userId=" + userId + "]";
	}
}
