package com.mijeong.trip.application.usecase;

import com.mijeong.trip.application.command.AddPlanItemCommand;
import com.mijeong.trip.application.command.MovePlanItemCommand;

public interface ItineraryCommandUseCase {

	/** 후보지를 날짜나 날짜 미정 칸에 담는다 (API-31). */
	AddedView addItem(AddPlanItemCommand command);

	/** 일정 항목의 순서와 날짜를 바꾼다 (API-33). */
	PlanItemMovedView moveItem(MovePlanItemCommand command);
}
