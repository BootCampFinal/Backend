package com.mijeong.global.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 화면의 주소. 여러 개면 첫 번째를 쓴다. */
@Component
public class FrontendAddress {

	private final String origin;

	FrontendAddress(@Value("${mijeong.frontend-origins}") String origins) {
		this.origin = origins.split(",")[0].strip().replaceAll("/+$", "");
	}

	public String url(String path) {
		return origin + path;
	}
}
