package com.mijeong.trip.application.usecase;

import com.mijeong.trip.application.command.AddPlaceCommand;

public interface PlaceCommandUseCase {

	/** 후보지를 담는다 (API-23). 이미 담은 곳이면 CONFLICT를 던진다. */
	AddedView addPlace(AddPlaceCommand command);
}
