package com.mijeong.publicplace.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.mijeong.publicplace.application.usecase.PlaceSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PlaceCategoryTest {

	@ParameterizedTest
	@CsvSource(nullValues = "없음", value = {
			"I20101, FOOD", // 백반/한정식
			"I21104, FOOD", // 요리 주점
			"I21201, CAFE", // 카페
			"I21001, CAFE", // 빵/도넛
			"I21008, CAFE", // 아이스크림/빙수
			"G20405, SHOP", // 편의점
			"G21802, SHOP", // 기념품점
			"I10103, ETC", // 펜션
			"R10409, SIGHT", // 수상/해양 레저업
			"I20701, 없음", // 구내식당
			"I21101, 없음", // 일반 유흥 주점
			"I21102, 없음", // 무도 유흥 주점
			"I10201, 없음", // 기숙사/고시원
			"G20902, 없음", // 여성 의류
			"S20701, 없음", // 미용실
			"'', 없음" })
	void 상가정보의_업종으로_태그를_정한다(String code, String tag) {
		assertThat(PlaceCategory.tagOf(PlaceSource.STORE, code).orElse(null)).isEqualTo(tag);
	}

	@ParameterizedTest
	@CsvSource(nullValues = "없음", value = {
			"NA020900, SIGHT", // 해수욕장
			"HS010700, SIGHT", // 사적지
			"VE070100, SIGHT", // 박물관
			"EX030300, SIGHT", // 체험농장
			"LS010700, SIGHT", // 승마
			"AC050100, ETC", // 야영장
			"SH060200, SHOP", // 상설시장
			"SH040300, 없음", // 사후면세점
			"FD010100, 없음", // 음식점
			"FD050100, 없음", // 카페
			"AC010100, 없음", // 호텔
			"VE050200, 없음", // 리조트
			"EV010200, 없음", // 축제
			"'', 없음" })
	void TourAPI의_분류로_태그를_정한다(String code, String tag) {
		assertThat(PlaceCategory.tagOf(PlaceSource.TOUR, code).orElse(null)).isEqualTo(tag);
	}

	@Test
	void 검색용_이름은_띄어쓰기와_기호를_뺀다() {
		assertThat(SearchName.of("돈사돈 (제주) 2호점 & Café-24")).isEqualTo("돈사돈제주2호점Café24");
		assertThat(SearchName.of("★ - ★")).isEmpty();
	}

}
