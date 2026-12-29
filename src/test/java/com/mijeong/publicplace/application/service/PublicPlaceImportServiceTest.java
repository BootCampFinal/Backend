package com.mijeong.publicplace.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mijeong.publicplace.application.port.PlaceSourceReader;
import com.mijeong.publicplace.application.port.PublicPlaceStore;
import com.mijeong.publicplace.application.port.SourcePlace;
import com.mijeong.publicplace.application.usecase.PlaceSource;
import com.mijeong.publicplace.application.usecase.PublicPlaceImportUseCase.ImportResult;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** 견본 자료로 넣기부터 저장까지 본다. 내 PC에 넣어 둔 진짜 자료가 바뀌지 않게 테스트마다 되돌린다. */
@SpringBootTest
@Transactional
class PublicPlaceImportServiceTest {

	private static final Instant FIRST = Instant.parse("2026-12-28T01:02:03.123456789Z");
	private static final Instant SECOND = FIRST.plusSeconds(60);

	@Autowired
	private PublicPlaceStore store;

	@Autowired
	private TransactionTemplate transaction;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void 처음_넣으면_이름_주소_좌표_태그가_들어가고_넣지_않을_곳은_빠진다() {
		ImportResult result = importAt(FIRST, List.of(place("import-test-1", "돈사돈 2호점", "I20107"),
				place("import-test-2", "미용실", "S20701"), place("import-test-3", "★", "I20107"),
				new SourcePlace("import-test-4", "좌표 없는 곳", "제주시", null, null, "I20107")));

		assertThat(result.read()).isEqualTo(4);
		assertThat(result.saved()).isEqualTo(1);
		Map<String, Object> row = jdbc.queryForMap("""
				SELECT source, name, search_name, address, tag_code, CAST(latitude AS CHAR) lat,
				  CAST(longitude AS CHAR) lng, is_open + 0 open_now, CAST(synced_at AS CHAR) synced
				FROM public_places WHERE source_key LIKE 'import-test-%'""");
		assertThat(row).containsEntry("source", "STORE").containsEntry("name", "돈사돈 2호점")
				.containsEntry("search_name", "돈사돈2호점").containsEntry("address", "제주시 길 1")
				.containsEntry("tag_code", "FOOD").containsEntry("lat", "33.5127646")
				.containsEntry("lng", "126.5255804").containsEntry("synced", "2026-12-28 01:02:03.123");
		assertThat(((Number) row.get("open_now")).intValue()).isOne();
	}

	@Test
	void 같은_자료를_다시_넣어도_줄과_번호가_그대로다() {
		List<SourcePlace> places = List.of(place("import-test-1", "하나", "I20107"),
				place("import-test-2", "둘", "I21201"));
		importAt(FIRST, places);
		List<Long> ids = ids();

		ImportResult again = importAt(SECOND, places);

		assertThat(ids()).hasSize(2).isEqualTo(ids);
		assertThat(again.closed()).isZero();
		assertThat(isOpen("import-test-1")).isTrue();
	}

	@Test
	void 새_자료에서_없어진_곳만_닫고_다시_나타나면_연다() {
		SourcePlace stays = place("import-test-1", "하나", "I20107");
		SourcePlace leaves = place("import-test-2", "둘", "I21201");
		jdbc.update("""
				INSERT INTO public_places (source, source_key, name, search_name, latitude, longitude, synced_at)
				VALUES ('TOUR', 'import-test-tour', '관광지', '관광지', 33.5, 126.5, '2020-01-01')""");
		importAt(FIRST, List.of(stays, leaves));

		assertThat(importAt(SECOND, List.of(place("import-test-1", "바뀐 이름", "I20107"))).closed()).isOne();
		assertThat(isOpen("import-test-1")).isTrue();
		assertThat(isOpen("import-test-2")).isFalse();
		assertThat(isOpen("import-test-tour")).as("다른 자료는 그대로").isTrue();
		assertThat(jdbc.queryForObject("SELECT name FROM public_places WHERE source_key = 'import-test-1'", String.class))
				.isEqualTo("바뀐 이름");

		importAt(SECOND.plusSeconds(60), List.of(stays, leaves));
		assertThat(isOpen("import-test-2")).isTrue();
	}

	@Test
	void 넣을_곳이_없거나_읽다가_실패하면_이미_있던_곳을_닫지_않는다() {
		importAt(FIRST, List.of(place("import-test-1", "하나", "I20107")));

		assertThatThrownBy(() -> importAt(SECOND, List.of())).hasMessageContaining("하나도 없어");
		assertThatThrownBy(() -> service(SECOND, () -> {
			throw new IllegalStateException("읽다가 끊김");
		}).importFrom(PlaceSource.STORE)).hasMessage("읽다가 끊김");
		assertThat(isOpen("import-test-1")).isTrue();
	}

	/** 되돌리는 것을 보려면 실제로 커밋해야 한다. 닫는 단계에서 실패시키므로 이미 있던 자료는 바뀌지 않는다. */
	@Test
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	void 저장하다가_실패하면_먼저_넣은_줄도_되돌린다() {
		PublicPlaceStore failing = new PublicPlaceStore() {
			@Override
			public boolean isEmpty(PlaceSource source) {
				return store.isEmpty(source);
			}

			@Override
			public void saveAll(PlaceSource source, List<NewPublicPlace> places, LocalDateTime syncedAt) {
				store.saveAll(source, places, syncedAt);
			}

			@Override
			public int closeNotSyncedAt(PlaceSource source, LocalDateTime syncedAt) {
				assertThat(ids()).as("실패하기 전에는 들어가 있다").hasSize(1);
				throw new IllegalStateException("저장하다가 실패");
			}
		};
		try {
			assertThatThrownBy(() -> new PublicPlaceImportService(
					List.of(reader(() -> List.of(place("import-test-1", "하나", "I20107")))), failing, transaction,
					Clock.fixed(FIRST, ZoneOffset.UTC)).importFrom(PlaceSource.STORE)).hasMessage("저장하다가 실패");
			assertThat(ids()).isEmpty();
		}
		finally {
			jdbc.update("DELETE FROM public_places WHERE source_key LIKE 'import-test-%'");
		}
	}

	private ImportResult importAt(Instant now, List<SourcePlace> places) {
		return service(now, () -> places).importFrom(PlaceSource.STORE);
	}

	private PublicPlaceImportService service(Instant now, Supplier<List<SourcePlace>> places) {
		return new PublicPlaceImportService(List.of(reader(places)), store, transaction,
				Clock.fixed(now, ZoneOffset.UTC));
	}

	private static PlaceSourceReader reader(Supplier<List<SourcePlace>> places) {
		return new PlaceSourceReader() {
			@Override
			public PlaceSource source() {
				return PlaceSource.STORE;
			}

			@Override
			public List<SourcePlace> readAll() {
				return places.get();
			}
		};
	}

	private static SourcePlace place(String key, String name, String category) {
		return new SourcePlace(key, name, "제주시 길 1", new BigDecimal("33.51276455"), new BigDecimal("126.5255804316"),
				category);
	}

	private List<Long> ids() {
		return jdbc.queryForList("SELECT id FROM public_places WHERE source_key LIKE 'import-test-%' ORDER BY source_key",
				Long.class);
	}

	private boolean isOpen(String key) {
		return jdbc.queryForObject("SELECT is_open FROM public_places WHERE source_key = ?", Boolean.class, key);
	}

}
