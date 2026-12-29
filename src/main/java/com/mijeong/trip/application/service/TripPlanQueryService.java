package com.mijeong.trip.application.service;

import com.mijeong.trip.application.usecase.TripPlanQueryUseCase;
import com.mijeong.trip.application.usecase.TripPlanView;
import com.mijeong.trip.application.usecase.TripPlanView.FolderView;
import com.mijeong.trip.application.usecase.TripPlanView.PlaceView;
import com.mijeong.trip.application.usecase.TripPlanView.PlanItemView;
import com.mijeong.trip.application.usecase.TripPlanView.TagView;
import com.mijeong.trip.domain.model.Place;
import com.mijeong.trip.domain.repository.FolderRepository;
import com.mijeong.trip.domain.repository.ItineraryRepository;
import com.mijeong.trip.domain.repository.PlaceRepository;
import com.mijeong.trip.domain.repository.TagRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class TripPlanQueryService implements TripPlanQueryUseCase {

	private final FolderRepository folderRepository;
	private final TagRepository tagRepository;
	private final PlaceRepository placeRepository;
	private final ItineraryRepository itineraryRepository;

	@Override
	public TripPlanView getPlan(long roomId) {
		return new TripPlanView(
				folderRepository.findAllByRoomId(roomId).stream()
						.map(folder -> new FolderView(folder.id(), folder.name(), folder.isDefault()))
						.toList(),
				tagRepository.findAllByRoomId(roomId).stream()
						.map(tag -> new TagView(tag.id(), tag.name(), tag.code().name()))
						.toList(),
				placeRepository.findAllByRoomId(roomId).stream().map(TripPlanQueryService::toPlaceView).toList(),
				itineraryRepository.findAllByRoomId(roomId).stream()
						.map(item -> new PlanItemView(item.id(), item.placeId(), item.dayNumber(), item.position(),
								item.startTime(), item.memo(), item.createdBy()))
						.toList());
	}

	private static PlaceView toPlaceView(Place place) {
		return new PlaceView(place.id(), place.folderId(), place.tagId(), place.name(), place.address(),
				place.latitude(), place.longitude(), place.description(), place.source().name(), place.publicPlaceId(),
				place.createdBy());
	}
}
