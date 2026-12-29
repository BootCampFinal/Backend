package com.mijeong.publicplace.application.service;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.global.error.FieldError;
import com.mijeong.publicplace.application.port.PublicPlaceFinder;
import com.mijeong.publicplace.application.port.PublicPlaceFinder.Area;
import com.mijeong.publicplace.application.port.PublicPlaceFinder.Condition;
import com.mijeong.publicplace.application.port.PublicPlaceFinder.Point;
import com.mijeong.publicplace.application.usecase.PublicPlacePage;
import com.mijeong.publicplace.application.usecase.PublicPlaceQueryUseCase;
import com.mijeong.publicplace.application.usecase.PublicPlaceSearch;
import com.mijeong.publicplace.application.usecase.PublicPlaceView;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class PublicPlaceQueryService implements PublicPlaceQueryUseCase {

	private static final int QUERY_MAX = 50;
	private static final int PAGE_SIZE = 15;
	private static final double LATITUDE_MAX = 90;
	private static final double LONGITUDE_MAX = 180;

	private final PublicPlaceFinder publicPlaceFinder;

	@Override
	public PublicPlacePage search(PublicPlaceSearch search) {
		String text = search.query() == null ? "" : search.query().strip();
		if (text.codePointCount(0, text.length()) > QUERY_MAX) {
			throw invalid("q", "검색어는 50자까지입니다.");
		}
		SearchWords words = SearchWords.of(text);
		if (words.words().isEmpty()) {
			throw invalid("q", words.near() ? "무엇을 찾을지 적어 주세요" : "검색어를 입력해 주세요.");
		}
		int number = search.page() == null ? 1 : search.page();
		if (number < 1) {
			throw invalid("page", "쪽 번호는 1부터입니다.");
		}
		Condition condition = conditionOf(words, areaOf(search), locationOf(search));
		// 하나 더 읽어 다음 쪽이 있는지 안다
		List<PublicPlaceView> found = publicPlaceFinder.search(condition, (number - 1L) * PAGE_SIZE, PAGE_SIZE + 1);
		return new PublicPlacePage(found.stream().limit(PAGE_SIZE).toList(), found.size() > PAGE_SIZE);
	}

	/**
	 * 「근처」는 현재 위치(없으면 지도 가운데)에서 가까운 순서다. 종류만 적었으면 지도 범위 안에서 가운데에서 가까운 순서이고,
	 * 범위 안에 없으면 밖에서 찾는다. 지역이나 가게 이름을 적었으면 지도 범위를 보지 않는다.
	 */
	private Condition conditionOf(SearchWords words, @Nullable Area area, @Nullable Point location) {
		boolean onlyTypes = words.onlyTypes();
		Condition condition = new Condition(words.joined(), words.toWords(!onlyTypes), null, null);
		Point center = area == null ? null
				: new Point((area.south() + area.north()) / 2, (area.west() + area.east()) / 2);
		if (words.near()) {
			return new Condition(condition.name(), condition.words(), null, location == null ? center : location);
		}
		if (!onlyTypes || area == null) {
			return condition;
		}
		Condition inside = new Condition(condition.name(), condition.words(), area, center);
		return publicPlaceFinder.exists(inside) ? inside
				: new Condition(condition.name(), condition.words(), null, center);
	}

	/** 지도 범위. 넷을 모두 보내지 않았으면 없다. */
	private static @Nullable Area areaOf(PublicPlaceSearch search) {
		Double south = search.south();
		Double west = search.west();
		Double north = search.north();
		Double east = search.east();
		if (south == null && west == null && north == null && east == null) {
			return null;
		}
		double s = coordinate("south", south, LATITUDE_MAX);
		double w = coordinate("west", west, LONGITUDE_MAX);
		double n = coordinate("north", north, LATITUDE_MAX);
		double e = coordinate("east", east, LONGITUDE_MAX);
		if (s > n) {
			throw invalid("south", "지도 범위의 남쪽이 북쪽보다 위에 있습니다.");
		}
		if (w > e) {
			throw invalid("west", "지도 범위의 서쪽이 동쪽보다 오른쪽에 있습니다.");
		}
		return new Area(s, w, n, e);
	}

	/** 현재 위치. 둘 다 보내지 않았으면 없다. */
	private static @Nullable Point locationOf(PublicPlaceSearch search) {
		if (search.latitude() == null && search.longitude() == null) {
			return null;
		}
		return new Point(coordinate("latitude", search.latitude(), LATITUDE_MAX),
				coordinate("longitude", search.longitude(), LONGITUDE_MAX));
	}

	/** 함께 보내야 하는 값이 빠졌거나 범위를 벗어나면 400이다. 오류 문구에 받은 값을 넣지 않는다. */
	private static double coordinate(String field, @Nullable Double value, double max) {
		// NaN은 어떤 비교도 참이 아니라서 함께 걸러진다
		if (value == null || !(Math.abs(value) <= max)) {
			throw invalid(field, "지도 범위나 현재 위치가 올바르지 않습니다.");
		}
		return value;
	}

	@Override
	public PublicPlaceView get(long publicPlaceId) {
		return publicPlaceFinder.find(publicPlaceId)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}

	private static BusinessException invalid(String field, String reason) {
		return BusinessException.invalidInput(List.of(new FieldError(field, reason)));
	}
}
