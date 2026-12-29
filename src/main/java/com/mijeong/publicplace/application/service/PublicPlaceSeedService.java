package com.mijeong.publicplace.application.service;

import com.mijeong.publicplace.application.port.PlaceSeedReader;
import com.mijeong.publicplace.application.port.PlaceSeedReader.SeedPlace;
import com.mijeong.publicplace.application.port.PublicPlaceStore;
import com.mijeong.publicplace.application.port.PublicPlaceStore.NewPublicPlace;
import com.mijeong.publicplace.application.usecase.PlaceSource;
import com.mijeong.publicplace.application.usecase.PublicPlaceSeedUseCase;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
class PublicPlaceSeedService implements PublicPlaceSeedUseCase {

	/** 이보다 적으면 아직 채우지 않은 것으로 본다. 테스트를 중간에 끄면 같은 DB에 시험용 장소가 몇 곳 남기 때문이다. */
	private static final int FILLED_MIN = 100;

	private final PlaceSeedReader reader;
	private final PublicPlaceStore store;
	private final Clock clock;

	@Override
	@Transactional
	public int fillEmpty() {
		List<PlaceSource> empty = Arrays.stream(PlaceSource.values()).filter(source -> store.count(source) < FILLED_MIN)
				.toList();
		if (empty.isEmpty()) {
			return 0;
		}
		List<SeedPlace> seeds = reader.readAll();
		LocalDateTime syncedAt = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS);
		int saved = 0;
		for (PlaceSource source : empty) {
			List<NewPublicPlace> places = seeds.stream().filter(seed -> seed.source() == source)
					.map(PublicPlaceSeedService::toNewPlace).toList();
			store.saveAll(source, places, syncedAt);
			saved += places.size();
		}
		return saved;
	}

	private static NewPublicPlace toNewPlace(SeedPlace seed) {
		return new NewPublicPlace(seed.key(), seed.name(), SearchName.of(seed.name()), seed.address(), seed.latitude(),
				seed.longitude(), seed.tagCode());
	}
}
