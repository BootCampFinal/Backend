package com.mijeong.trip.application.service;

import com.mijeong.trip.application.usecase.TripPlanCommandUseCase;
import com.mijeong.trip.domain.model.Folder;
import com.mijeong.trip.domain.model.Itinerary;
import com.mijeong.trip.domain.model.Tag;
import com.mijeong.trip.domain.repository.DeletionRepository;
import com.mijeong.trip.domain.repository.FolderRepository;
import com.mijeong.trip.domain.repository.ItineraryRepository;
import com.mijeong.trip.domain.repository.PlaceRepository;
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
	private final PlaceRepository placeRepository;
	private final DeletionRepository deletionRepository;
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

	/** 외래 키 때문에 이 순서로 지운다. 일정 항목과 옮긴 후보지 기록은 후보지를 지울 때 DB가 함께 지운다 (07 1장). */
	@Override
	public void deleteAll(long roomId) {
		placeRepository.deleteAllByRoomId(roomId);
		folderRepository.deleteAllByRoomId(roomId);
		tagRepository.deleteAllByRoomId(roomId);
		deletionRepository.deleteAllByRoomId(roomId);
	}
}
