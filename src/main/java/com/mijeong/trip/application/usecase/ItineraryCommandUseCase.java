package com.mijeong.trip.application.usecase;

import com.mijeong.trip.application.command.AddPlanItemCommand;
import com.mijeong.trip.application.command.EditPlanItemCommand;
import com.mijeong.trip.application.command.MovePlanItemCommand;

public interface ItineraryCommandUseCase {

	/** 후보지를 날짜나 날짜 미정 칸에 담는다 (API-31). */
	AddedView addItem(AddPlanItemCommand command);

	/** 일정 항목의 순서와 날짜를 바꾼다 (API-33). */
	PlanItemMovedView moveItem(MovePlanItemCommand command);

	/** 시작 시각과 메모 가운데 보낸 것만 고친다 (API-32). */
	PlanItemEditedView editItem(EditPlanItemCommand command);

	/** 일정에서 뺀다. 후보지는 폴더에 남는다 (API-34). */
	RemovedView removeItem(long roomId, long userId, long itemId);
}
