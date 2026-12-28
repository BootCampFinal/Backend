package com.mijeong.publicplace.application.port;

import java.math.BigDecimal;

/** 자료에서 읽은 그대로의 한 곳. 좌표는 없을 수 있다. */
public record SourcePlace(String key, String name, String address, BigDecimal latitude, BigDecimal longitude,
		String categoryCode) {
}
