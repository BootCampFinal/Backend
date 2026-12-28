package com.mijeong.publicplace.application.usecase;

import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

/** @param tagCode 장소 종류에 맞는 태그. CUSTOM은 없다 */
public record PublicPlaceView(long id, String name, @Nullable String address, BigDecimal latitude,
		BigDecimal longitude, String tagCode) {
}
