package com.mijeong.trip.application.service;

import com.mijeong.trip.application.port.PublicPlacePort;
import com.mijeong.trip.application.port.PublicPlacePort.FoundPlace;
import com.mijeong.trip.application.port.PublicPlacePort.FoundPlaces;
import com.mijeong.trip.application.port.RoomPort;
import com.mijeong.trip.application.usecase.PlaceQueryUseCase;
import com.mijeong.trip.application.usecase.PlaceSearchView;
import com.mijeong.trip.application.usecase.PlaceSearchView.SearchedPlaceView;
import com.mijeong.trip.domain.repository.PlaceRepository;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class PlaceQueryService implements PlaceQueryUseCase {

	private final PlaceRepository placeRepository;
	private final RoomPort roomPort;
	private final PublicPlacePort publicPlacePort;

	@Override
	public PlaceSearchView search(long roomId, long userId, @Nullable String query, @Nullable Integer page) {
		roomPort.requireEditor(roomId, userId);
		FoundPlaces found = publicPlacePort.search(query, page);
		Set<Long> added = placeRepository.findAddedPublicPlaceIds(roomId,
				found.items().stream().map(FoundPlace::id).toList());
		return new PlaceSearchView(found.items().stream()
				.map(place -> new SearchedPlaceView(place.id(), place.name(), place.address(),
						place.latitude().doubleValue(), place.longitude().doubleValue(), added.contains(place.id())))
				.toList(), found.hasNext());
	}
}
