package com.mijeong.room.application.usecase;

import com.mijeong.room.application.command.ChangeLinkRoleCommand;
import com.mijeong.room.application.command.JoinRoomCommand;

public interface InviteCommandUseCase {

	/** 새 링크 만들기 (API-13). 쓸 수 있는 링크가 있으면 CONFLICT를 던진다. 화면에 보이는 것이 바뀌지 않아 버전은 그대로다. */
	InviteView createInvite(long roomId, long userId);

	/** 링크로 들어온 사람의 권한 정하기 (API-14). 이미 들어온 사람의 권한은 그대로다. */
	LinkRoleChangedView changeLinkRole(ChangeLinkRoleCommand command);

	/** 입장하기 (API-16). 이미 일행이면 만료된 링크여도 바꾸는 것 없이 성공한다. */
	JoinedRoomView join(JoinRoomCommand command);
}
