package com.mijeong.publicplace.infrastructure.source;

import com.mijeong.publicplace.application.port.PlaceSourceReader;
import com.mijeong.publicplace.application.port.SourcePlace;
import com.mijeong.publicplace.application.usecase.PlaceSource;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** TourAPI의 지역별 목록에서 제주를 모두 받는다. 요청 주소에 인증키가 있으므로 주소와 원래 예외를 밖으로 내보내지 않는다. */
@Component
class TourApiReader implements PlaceSourceReader {

	private static final String JEJU = "50";
	private static final int PAGE_SIZE = 1000;
	private static final JsonMapper JSON = new JsonMapper();

	private final String key;
	private final RestClient http;

	@Autowired
	TourApiReader(@Value("${TOUR_API_KEY:}") String key) {
		this(key, RestClient.builder().requestFactory(requestFactory()));
	}

	TourApiReader(String key, RestClient.Builder http) {
		this.key = key;
		this.http = http.build();
	}

	private static SimpleClientHttpRequestFactory requestFactory() {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(Duration.ofSeconds(10));
		factory.setReadTimeout(Duration.ofSeconds(60));
		return factory;
	}

	@Override
	public PlaceSource source() {
		return PlaceSource.TOUR;
	}

	@Override
	public List<SourcePlace> readAll() {
		if (key.isBlank()) {
			throw new IllegalStateException("환경변수 TOUR_API_KEY가 없습니다");
		}
		Map<String, SourcePlace> places = new LinkedHashMap<>();
		int total;
		int page = 1;
		do {
			JsonNode body = fetch(page);
			total = body.path("totalCount").asInt(0);
			for (JsonNode item : body.path("items").path("item")) {
				if (!text(item, "lDongRegnCd").equals(JEJU)) {
					throw new IllegalStateException("제주가 아닌 자료가 있어 멈췄습니다");
				}
				places.put(text(item, "contentid"), toPlace(item));
			}
		}
		while (page++ * PAGE_SIZE < total);
		if (places.size() != total) {
			throw new IllegalStateException("TourAPI 자료를 다 받지 못했습니다: %d곳 중 %d곳".formatted(total, places.size()));
		}
		return List.copyOf(places.values());
	}

	private JsonNode fetch(int page) {
		URI uri = URI.create("https://apis.data.go.kr/B551011/KorService2/areaBasedList2?MobileOS=ETC&MobileApp=mijeong"
				+ "&_type=json&arrange=A&lDongRegnCd=" + JEJU + "&numOfRows=" + PAGE_SIZE + "&pageNo=" + page
				+ "&serviceKey=" + URLEncoder.encode(key, StandardCharsets.UTF_8));
		String json;
		try {
			json = http.get().uri(uri).retrieve().body(String.class);
		}
		catch (RestClientResponseException e) {
			throw new IllegalStateException("TourAPI가 오류로 답했습니다: HTTP " + e.getStatusCode().value());
		}
		catch (RestClientException e) {
			throw new IllegalStateException("TourAPI에 연결하지 못했습니다");
		}
		try {
			JsonNode response = JSON.readTree(json == null ? "" : json).path("response");
			String code = response.path("header").path("resultCode").asString("");
			if (code.equals("0000")) {
				return response.path("body");
			}
			throw new IllegalStateException("TourAPI가 오류로 답했습니다: 결과 코드 " + (code.isEmpty() ? "없음" : code));
		}
		catch (JacksonException e) {
			throw new IllegalStateException("TourAPI의 답이 JSON이 아닙니다. 인증키를 확인해 주세요");
		}
	}

	private static SourcePlace toPlace(JsonNode item) {
		String address = (text(item, "addr1") + " " + text(item, "addr2")).strip();
		return new SourcePlace(text(item, "contentid"), text(item, "title"), address.isEmpty() ? null : address,
				coordinate(item, "mapy"), coordinate(item, "mapx"), text(item, "lclsSystm3"));
	}

	private static String text(JsonNode item, String field) {
		return item.path(field).asString("").strip();
	}

	/** 좌표를 모르는 곳은 빈 글자나 0으로 온다. */
	private static BigDecimal coordinate(JsonNode item, String field) {
		String value = text(item, field);
		if (value.isEmpty()) {
			return null;
		}
		BigDecimal number = new BigDecimal(value);
		return number.signum() == 0 ? null : number;
	}

}
