package com.mijeong.trip.application.port;

import com.mijeong.trip.application.usecase.PlaceSearch;
import com.mijeong.trip.domain.model.TagCode;
import java.math.BigDecimal;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** 장소를 찾는 일은 publicplace에 맡긴다. */
public interface PublicPlacePort {

	/** 검색어, 쪽 번호, 지도 범위, 현재 위치가 틀리면 INVALID_INPUT을 던진다. */
	FoundPlaces search(PlaceSearch search);

	/** 없는 번호면 NOT_FOUND를 던진다. */
	FoundPlace get(long publicPlaceId);

	record FoundPlaces(List<FoundPlace> items, boolean hasNext) {
	}

	record FoundPlace(long id, String name, @Nullable String address, BigDecimal latitude, BigDecimal longitude,
			TagCode tagCode) {
	}
}
