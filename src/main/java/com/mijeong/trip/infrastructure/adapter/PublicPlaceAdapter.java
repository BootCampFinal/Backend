package com.mijeong.trip.infrastructure.adapter;

import com.mijeong.publicplace.application.usecase.PublicPlacePage;
import com.mijeong.publicplace.application.usecase.PublicPlaceQueryUseCase;
import com.mijeong.publicplace.application.usecase.PublicPlaceView;
import com.mijeong.trip.application.port.PublicPlacePort;
import com.mijeong.trip.domain.model.TagCode;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class PublicPlaceAdapter implements PublicPlacePort {

	private final PublicPlaceQueryUseCase publicPlaceQueryUseCase;

	@Override
	public FoundPlaces search(@Nullable String query, @Nullable Integer page) {
		PublicPlacePage found = publicPlaceQueryUseCase.search(query, page);
		return new FoundPlaces(found.items().stream().map(PublicPlaceAdapter::toFound).toList(), found.hasNext());
	}

	@Override
	public FoundPlace get(long publicPlaceId) {
		return toFound(publicPlaceQueryUseCase.get(publicPlaceId));
	}

	private static FoundPlace toFound(PublicPlaceView place) {
		return new FoundPlace(place.id(), place.name(), place.address(), place.latitude(), place.longitude(),
				TagCode.valueOf(place.tagCode()));
	}
}
