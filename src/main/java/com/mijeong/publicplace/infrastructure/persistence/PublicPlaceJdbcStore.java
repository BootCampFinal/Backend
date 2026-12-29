package com.mijeong.publicplace.infrastructure.persistence;

import com.mijeong.publicplace.application.port.PublicPlaceStore;
import com.mijeong.publicplace.application.usecase.PlaceSource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** 몇만 줄을 한 번에 넣고 덮어쓰므로 JPA 대신 SQL을 쓴다. */
@Repository
class PublicPlaceJdbcStore implements PublicPlaceStore {

	private final JdbcTemplate jdbc;

	PublicPlaceJdbcStore(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public boolean isEmpty(PlaceSource source) {
		return !jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM public_places WHERE source = ?)", Boolean.class,
				source.name());
	}

	@Override
	public void saveAll(PlaceSource source, List<NewPublicPlace> places, LocalDateTime syncedAt) {
		List<Object[]> rows = places.stream().map(place -> new Object[] { source.name(), place.key(), place.name(),
				place.searchName(), place.address(), round(place.latitude()), round(place.longitude()), place.tagCode(),
				syncedAt }).toList();
		jdbc.batchUpdate("""
				INSERT INTO public_places
				  (source, source_key, name, search_name, address, latitude, longitude, tag_code, is_open, synced_at)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?, 1, ?) AS fresh
				ON DUPLICATE KEY UPDATE name = fresh.name, search_name = fresh.search_name, address = fresh.address,
				  latitude = fresh.latitude, longitude = fresh.longitude, tag_code = fresh.tag_code,
				  is_open = 1, synced_at = fresh.synced_at""", rows);
	}

	@Override
	public int closeNotSyncedAt(PlaceSource source, LocalDateTime syncedAt) {
		return jdbc.update("UPDATE public_places SET is_open = 0 WHERE source = ? AND is_open = 1 AND synced_at <> ?",
				source.name(), syncedAt);
	}

	/** DB는 소수점 아래 7자리까지 담는다. */
	private static BigDecimal round(BigDecimal coordinate) {
		return coordinate.setScale(7, RoundingMode.HALF_UP);
	}

}
