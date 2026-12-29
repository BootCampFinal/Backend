package com.mijeong.trip.application.service;

import com.mijeong.trip.application.usecase.TripPlanCommandUseCase;
import com.mijeong.trip.domain.model.Folder;
import com.mijeong.trip.domain.model.Itinerary;
import com.mijeong.trip.domain.model.Tag;
import com.mijeong.trip.domain.repository.FolderRepository;
import com.mijeong.trip.domain.repository.ItineraryRepository;
import com.mijeong.trip.domain.repository.TagRepository;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 회의실이 시킨 일을 회의실의 트랜잭션 안에서 한다. */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
class TripPlanCommandService implements TripPlanCommandUseCase {

	private final FolderRepository folderRepository;
	private final TagRepository tagRepository;
	private final ItineraryRepository itineraryRepository;
	private final Clock clock;

	@Override
	public void createDefaults(long roomId) {
		folderRepository.add(Folder.createDefault(roomId, clock.instant()));
		tagRepository.addAll(Tag.createDefaults(roomId));
	}

	@Override
	public int moveItemsAfter(long roomId, int tripDays) {
		Itinerary itinerary = new Itinerary(roomId, tripDays, itineraryRepository.findAllByRoomId(roomId));
		Itinerary.Shortened shortened = itinerary.shorten(clock.instant());
		itineraryRepository.updatePositions(shortened.moved());
		return shortened.movedOutCount();
	}
}
