package com.mijeong.publicplace.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.mijeong.publicplace.application.port.PlaceSeedReader;
import com.mijeong.publicplace.application.port.PlaceSeedReader.SeedPlace;
import com.mijeong.publicplace.application.usecase.PlaceSource;
import com.mijeong.publicplace.application.usecase.PublicPlaceQueryUseCase;
import com.mijeong.publicplace.application.usecase.PublicPlaceSeedUseCase;
import com.mijeong.publicplace.application.usecase.PublicPlaceView;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** 레포에 둔 진짜 파일로 본다. 내 PC에 넣어 둔 자료가 바뀌지 않게 테스트마다 되돌린다. */
@SpringBootTest
@Transactional
class PublicPlaceSeedServiceTest {

	@Autowired
	private PublicPlaceSeedUseCase seed;
	@Autowired
	private PlaceSeedReader reader;
	@Autowired
	private PublicPlaceQueryUseCase query;
	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void 비운다() {
		jdbc.update("DELETE FROM public_places");
	}

	@Test
	void 비어_있으면_모두_채워_바로_검색되고_다시_켜도_그대로다() {
		int saved = seed.fillEmpty();

		assertThat(saved).isEqualTo(reader.readAll().size()).isEqualTo(count("STORE") + count("TOUR"));
		assertThat(query.search("성산 일출봉", null).items()).extracting(PublicPlaceView::name)
				.anyMatch(name -> name.contains("성산일출봉"));
		assertThat(seed.fillEmpty()).isZero();
	}

	/** 직접 넣은 새 자료를 레포의 옛 자료로 덮어쓰지 않는다. */
	@Test
	void 이미_있는_자료는_두고_없는_자료만_채운다() {
		jdbc.update("""
				INSERT INTO public_places (source, source_key, name, search_name, latitude, longitude, is_open, synced_at)
				VALUES ('STORE', 'seed-test', '내가 넣은 곳', '내가넣은곳', 33.5, 126.5, 0, '2026-12-01')""");

		seed.fillEmpty();

		assertThat(count("STORE")).isOne();
		assertThat(count("TOUR")).isPositive();
	}

	@Test
	void 파일에는_제주_장소만_있고_이름과_태그와_번호가_바르다() {
		List<SeedPlace> places = reader.readAll();

		assertThat(places).extracting(SeedPlace::source).contains(PlaceSource.STORE, PlaceSource.TOUR);
		assertThat(places).extracting(place -> place.source() + place.key()).doesNotHaveDuplicates();
		assertThat(places).allSatisfy(place -> {
			assertThat(SearchName.of(place.name())).isNotEmpty();
			assertThat(place.tagCode()).isIn(Set.of("FOOD", "CAFE", "SIGHT", "SHOP", "ETC"));
			assertThat(place.latitude().doubleValue()).isBetween(33.0, 34.1);
			assertThat(place.longitude().doubleValue()).isBetween(126.0, 127.1);
		});
	}

	private int count(String source) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM public_places WHERE source = ?", Integer.class, source);
	}
}
