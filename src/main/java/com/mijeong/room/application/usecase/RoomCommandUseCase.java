package com.mijeong.room.application.usecase;

import com.mijeong.room.application.command.CreateRoomCommand;
import com.mijeong.room.application.command.EditRoomCommand;
import org.jspecify.annotations.Nullable;

public interface RoomCommandUseCase {

	/** 회의실 만들기 (API-08). 방장, 초대 링크, 기본 폴더, 태그를 함께 만든다. */
	RoomCreatedView createRoom(CreateRoomCommand command);

	/** 이름, 설명, 기간 고치기 (API-09). 빠지는 날의 일정은 날짜 미정 칸으로 옮긴다. */
	RoomEditedView editRoom(EditRoomCommand command);

	/** 회의실과 딸린 것을 모두 지운다 (API-10). 방장만 할 수 있고 되돌릴 수 없다. */
	void deleteRoom(long roomId, long userId, @Nullable String name);
}
