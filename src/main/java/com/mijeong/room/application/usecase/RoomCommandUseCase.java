package com.mijeong.room.application.usecase;

import com.mijeong.room.application.command.CreateRoomCommand;

public interface RoomCommandUseCase {

	/** 회의실 만들기 (API-08). 방장, 초대 링크, 기본 폴더, 태그를 함께 만든다. */
	RoomCreatedView createRoom(CreateRoomCommand command);
}
