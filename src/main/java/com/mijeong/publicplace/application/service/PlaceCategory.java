package com.mijeong.publicplace.application.service;

import com.mijeong.publicplace.application.usecase.PlaceSource;
import java.util.Optional;
import java.util.Set;

/** 넣을 업종과 자동으로 달 태그. 여기서 태그를 정하지 않은 업종은 넣지 않는다. */
final class PlaceCategory {

	/** 구내식당, 일반 유흥 주점, 무도 유흥 주점 */
	private static final Set<String> STORE_NOT_FOOD = Set.of("I20701", "I21101", "I21102");

	/** 카페, 빵/도넛, 아이스크림/빙수 */
	private static final Set<String> STORE_CAFE = Set.of("I21201", "I21001", "I21008");

	/** 슈퍼마켓, 편의점, 건어물/젓갈, 수산물, 채소/과일, 서점, 예술품, 기념품점 */
	private static final Set<String> STORE_SHOP = Set.of("G20404", "G20405", "G20504", "G20505", "G20506", "G21301",
			"G21801", "G21802");

	/** 기숙사/고시원 */
	private static final String STORE_DORMITORY = "I10201";

	/** 수상/해양 레저업 */
	private static final String STORE_WATER_LEISURE = "R10409";

	private PlaceCategory() {
	}

	static Optional<String> tagOf(PlaceSource source, String categoryCode) {
		return Optional.ofNullable(switch (source) {
			case STORE -> storeTag(categoryCode);
			case TOUR -> tourTag(categoryCode);
		});
	}

	/** 상권업종소분류코드로 고른다. */
	private static String storeTag(String code) {
		if (STORE_CAFE.contains(code)) {
			return "CAFE";
		}
		if (code.startsWith("I2")) {
			return STORE_NOT_FOOD.contains(code) ? null : "FOOD";
		}
		if (code.startsWith("I1")) {
			return code.equals(STORE_DORMITORY) ? null : "ETC";
		}
		if (STORE_SHOP.contains(code)) {
			return "SHOP";
		}
		return code.equals(STORE_WATER_LEISURE) ? "SIGHT" : null;
	}

	/** 분류체계 소분류 코드(lclsSystm3)로 고른다. 음식점과 숙박은 상가정보와 겹쳐서 넣지 않는다. */
	private static String tourTag(String code) {
		if (code.startsWith("AC05")) { // 캠핑
			return "ETC";
		}
		if (code.startsWith("SH06")) { // 시장
			return "SHOP";
		}
		if (code.equals("VE050200")) { // 리조트
			return null;
		}
		return code.matches("(NA|HS|VE|EX|LS).*") ? "SIGHT" : null; // 자연, 역사, 문화, 체험, 레저
	}

}
