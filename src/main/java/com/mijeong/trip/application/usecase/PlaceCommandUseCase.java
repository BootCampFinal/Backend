package com.mijeong.trip.application.usecase;

import com.mijeong.trip.application.command.AddPlaceCommand;

public interface PlaceCommandUseCase {

	/** 후보지를 담는다 (API-23). 이미 담은 곳이면 CONFLICT를 던진다. */
	AddedView addPlace(AddPlaceCommand command);

	/** 후보지를 담긴 일정과 함께 숨긴다 (API-25). 이 회의실에 없거나 지운 곳이면 NOT_FOUND를 던진다. */
	RemovedView deletePlace(long roomId, long userId, long placeId);
}
