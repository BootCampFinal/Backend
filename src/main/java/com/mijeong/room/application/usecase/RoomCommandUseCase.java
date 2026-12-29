package com.mijeong.room.application.usecase;

import com.mijeong.room.application.command.CreateRoomCommand;
import com.mijeong.room.application.command.EditRoomCommand;

public interface RoomCommandUseCase {

	/** 회의실 만들기 (API-08). 방장, 초대 링크, 기본 폴더, 태그를 함께 만든다. */
	RoomCreatedView createRoom(CreateRoomCommand command);

	/** 이름, 설명, 기간 고치기 (API-09). 빠지는 날의 일정은 날짜 미정 칸으로 옮긴다. */
	RoomEditedView editRoom(EditRoomCommand command);
}
