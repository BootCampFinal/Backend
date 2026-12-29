package com.mijeong.room.application.usecase;

import com.mijeong.room.application.command.ChangeMemberRoleCommand;
import com.mijeong.room.application.command.DecideEditRequestCommand;

public interface MemberCommandUseCase {

	/** 편집 권한 요청하기 (API-17). 뷰어가 아니면 FORBIDDEN, 답을 기다리는 요청이 있으면 CONFLICT를 던진다. */
	EditRequestChangedView requestEdit(long roomId, long userId);

	/** 요청 허용하거나 거절하기 (API-18). 이미 끝난 요청이면 CONFLICT를 던진다. */
	EditRequestChangedView decideEditRequest(DecideEditRequestCommand command);

	/** 일행 권한 바꾸기 (API-19). 방장 자신이면 CONFLICT를 던진다. 답을 기다리던 요청은 편집자가 되면 허용으로 끝난다. */
	MemberRoleChangedView changeRole(ChangeMemberRoleCommand command);

	/** 내보내기 (API-20). 초대 링크도 새것으로 바뀐다. 방장 자신이면 CONFLICT, 이미 없는 일행이면 NOT_FOUND를 던진다. */
	MemberRemovedView remove(long roomId, long userId, long memberId);

	/** 스스로 나가기 (API-21). 초대 링크는 그대로 둔다. 방장이면 CONFLICT를 던진다. */
	void leave(long roomId, long userId);
}
