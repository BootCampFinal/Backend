package com.mijeong.publicplace.application.service;

import com.mijeong.publicplace.application.port.PlaceSourceReader;
import com.mijeong.publicplace.application.port.PublicPlaceStore;
import com.mijeong.publicplace.application.port.PublicPlaceStore.NewPublicPlace;
import com.mijeong.publicplace.application.port.SourcePlace;
import com.mijeong.publicplace.application.usecase.PlaceSource;
import com.mijeong.publicplace.application.usecase.PublicPlaceImportUseCase;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
class PublicPlaceImportService implements PublicPlaceImportUseCase {

	private final List<PlaceSourceReader> readers;
	private final PublicPlaceStore store;
	private final TransactionTemplate transaction;
	private final Clock clock;

	PublicPlaceImportService(List<PlaceSourceReader> readers, PublicPlaceStore store, TransactionTemplate transaction,
			Clock clock) {
		this.readers = readers;
		this.store = store;
		this.transaction = transaction;
		this.clock = clock;
	}

	@Override
	public ImportResult importFrom(PlaceSource source) {
		// 읽는 데 오래 걸리므로 트랜잭션은 다 읽은 뒤에 시작한다
		List<SourcePlace> read = readerOf(source).readAll();
		List<NewPublicPlace> places = read.stream().map(place -> toNewPlace(source, place)).flatMap(Optional::stream)
				.toList();
		if (places.isEmpty()) {
			throw new IllegalStateException("넣을 장소가 하나도 없어 멈췄습니다. 자료를 확인해 주세요: " + source);
		}
		// synced_at은 1/1000초까지 저장한다. 더 자세한 값을 그대로 쓰면 방금 넣은 줄과 비교할 때 달라진다
		LocalDateTime syncedAt = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS);
		// 한계: 없어진 곳을 자료 전체에서 찾는다. 제주 밖의 자료를 넣기 전에 지역별로 바꿔야 한다
		int closed = transaction.execute(status -> {
			store.saveAll(source, places, syncedAt);
			return store.closeNotSyncedAt(source, syncedAt);
		});
		return new ImportResult(read.size(), places.size(), closed);
	}

	private PlaceSourceReader readerOf(PlaceSource source) {
		return readers.stream().filter(reader -> reader.source() == source).findFirst().orElseThrow();
	}

	/** 넣지 않을 업종이거나, 좌표가 없거나, 이름에 글자가 없어 찾을 수 없으면 비어 있다. */
	private static Optional<NewPublicPlace> toNewPlace(PlaceSource source, SourcePlace place) {
		String searchName = SearchName.of(place.name());
		if (place.latitude() == null || place.longitude() == null || searchName.isEmpty()) {
			return Optional.empty();
		}
		return PlaceCategory.tagOf(source, place.categoryCode()).map(tag -> new NewPublicPlace(place.key(), place.name(),
				searchName, place.address(), place.latitude(), place.longitude(), tag));
	}

}
