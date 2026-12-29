package com.mijeong.publicplace.application.port;

import com.mijeong.publicplace.application.usecase.PlaceSource;
import java.math.BigDecimal;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** 레포에 함께 둔 장소 자료를 읽는다. */
public interface PlaceSeedReader {

	List<SeedPlace> readAll();

	/** 업종을 골라 태그까지 정해 둔 한 곳. */
	record SeedPlace(PlaceSource source, String key, String name, @Nullable String address, BigDecimal latitude,
			BigDecimal longitude, String tagCode) {
	}
}
