package com.mijeong.room.application.usecase;

import com.mijeong.room.application.command.ChangeLinkRoleCommand;
import com.mijeong.room.application.command.JoinRoomCommand;

public interface InviteCommandUseCase {

	/** 링크로 들어온 사람의 권한 정하기 (API-14). 이미 들어온 사람의 권한은 그대로다. */
	LinkRoleChangedView changeLinkRole(ChangeLinkRoleCommand command);

	/** 입장하기 (API-16). 이미 일행이면 만료된 링크여도 바꾸는 것 없이 성공한다. */
	JoinedRoomView join(JoinRoomCommand command);
}
