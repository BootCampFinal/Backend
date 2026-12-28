package com.mijeong.publicplace.infrastructure.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.mijeong.publicplace.application.port.SourcePlace;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

class TourApiReaderTest {

	private static final String KEY = "test+key/1==";
	private static final String KEY_IN_URL = "test%2Bkey%2F1%3D%3D";

	private final RestClient.Builder http = RestClient.builder();
	private final MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
	private final TourApiReader reader = new TourApiReader(KEY, http);

	@Test
	void 여러_쪽을_끝까지_받고_인증키를_URL_인코딩한다() {
		answer("pageNo=1&serviceKey=" + KEY_IN_URL, page(1001, 1, 1000));
		answer("pageNo=2&serviceKey=" + KEY_IN_URL, page(1001, 1001, 1001));

		assertThat(reader.readAll()).hasSize(1001).first().isEqualTo(new SourcePlace("1", "장소1", "제주시 1 2층",
				new BigDecimal("33.5"), new BigDecimal("126.5"), "NA020900"));
		server.verify();
	}

	@Test
	void 좌표가_비었거나_0이면_없는_것으로_읽는다() {
		answer("pageNo=1", page(1, 1, 1).replace("126.5", "").replace("33.5", "0"));

		SourcePlace place = reader.readAll().getFirst();
		assertThat(place.longitude()).isNull();
		assertThat(place.latitude()).isNull();
	}

	@Test
	void 받은_개수가_모자라면_멈춘다() {
		answer("pageNo=1", page(3, 1, 2));

		assertThat(catchThrowable(reader::readAll)).hasMessageContaining("3곳 중 2곳");
	}

	@Test
	void 제주가_아닌_자료가_섞이면_멈춘다() {
		answer("pageNo=1", page(1, 1, 1).replace("\"lDongRegnCd\":\"50\"", "\"lDongRegnCd\":\"26\""));

		assertThat(catchThrowable(reader::readAll)).hasMessageContaining("제주가 아닌 자료");
	}

	@Test
	void 실패해도_인증키가_오류에_나오지_않는다() {
		assertKeyHidden(withServerError(), "HTTP 500");
		assertKeyHidden(withException(new IOException("끊김")), "연결하지 못했습니다");
		assertKeyHidden(withSuccess("<error>" + KEY + "</error>", MediaType.APPLICATION_XML), "JSON이 아닙니다");
		assertKeyHidden(withSuccess("{\"response\":{\"header\":{\"resultCode\":\"30\"}}}", MediaType.APPLICATION_JSON),
				"결과 코드 30");
	}

	@Test
	void 인증키가_없으면_부르지_않고_멈춘다() {
		assertThat(catchThrowable(() -> new TourApiReader("", http).readAll())).hasMessageContaining("TOUR_API_KEY");
	}

	private void assertKeyHidden(ResponseCreator response, String message) {
		server.reset();
		server.expect(requestTo(containsString("pageNo=1"))).andRespond(response);
		Throwable error = catchThrowable(reader::readAll);
		StringWriter printed = new StringWriter();
		error.printStackTrace(new PrintWriter(printed));
		assertThat(printed.toString()).contains(message).doesNotContain(KEY, KEY_IN_URL);
	}

	private void answer(String url, String json) {
		server.expect(requestTo(containsString(url))).andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
	}

	private static String page(int total, int from, int to) {
		String items = IntStream.rangeClosed(from, to).mapToObj(i -> """
				{"contentid":"%d","title":"장소%d","addr1":"제주시 %d","addr2":"2층","mapx":"126.5","mapy":"33.5",\
				"lDongRegnCd":"50","lclsSystm3":"NA020900"}""".formatted(i, i, i)).collect(Collectors.joining(","));
		return """
				{"response":{"header":{"resultCode":"0000"},"body":{"items":{"item":[%s]},"totalCount":%d}}}"""
				.formatted(items, total);
	}

}
