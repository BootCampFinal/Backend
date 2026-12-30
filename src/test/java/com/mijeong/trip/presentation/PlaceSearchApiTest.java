package com.mijeong.trip.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import com.mijeong.RoomTestData;
import com.mijeong.TestApi;
import com.mijeong.TestApi.Result;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

/** API-22의 「2단계에서 더하는 것」. 장소는 제주에서 먼 (10, 10) 둘레에 두어 다른 자료와 섞이지 않게 한다. */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class PlaceSearchApiTest {

	/** 가운데가 (10, 10)인 지도 범위 */
	private static final String MAP = "&south=9.9&west=9.9&north=10.1&east=10.1";

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	JsonMapper json;

	private final String word = "곳" + UUID.randomUUID().toString().substring(0, 8);
	private RoomTestData data;
	private TestApi api;
	private long younghee;
	private long minsu;
	private long roomId;

	@BeforeEach
	void 회의실을_만든다() throws Exception {
		data = new RoomTestData(jdbc);
		api = new TestApi(mvc, json);
		younghee = data.user("영희");
		minsu = data.user("민수");
		roomId = api.post(younghee, "/api/rooms", "{\"name\": \"제주\"}").data("/id").asLong();
		data.join(roomId, minsu, "VIEWER", "ACTIVE");
	}

	@AfterEach
	void 만든_것을_지운다() {
		data.clear();
	}

	@Test
	void t85_지역과_종류를_적으면_그_지역의_그_종류를_찾는다() throws Exception {
		String region = word + "읍";
		long noCafeInName = place(word + " 바다", "제주특별자치도 " + region + " 1", "CAFE", 10, 10);
		long food = place(word + " 국수", "제주특별자치도 " + region + " 2", "FOOD", 10, 10);
		long elsewhere = place(word + " 노을", "제주특별자치도 다른읍 3", "CAFE", 10, 10);
		long closed = place(word + " 닫음", "제주특별자치도 " + region + " 4", "CAFE", 10, 10);
		jdbc.update("UPDATE public_places SET is_open = 0 WHERE id = ?", closed);

		assertThat(search(region + " 커피숍")).containsExactly(noCafeInName);
		// 지역을 적었으면 지도 범위로 거르지 않는다
		assertThat(search(region + " 카페", "&south=50&west=50&north=51&east=51")).containsExactly(noCafeInName);
		assertThat(search(region + " 맛집")).containsExactly(food);
		assertThat(search("다른읍 " + word)).containsExactly(elsewhere);
		// 「제주도」는 주소의 「제주」로 본다
		assertThat(search("제주도 " + region + " 음식점")).containsExactly(food);
	}

	@Test
	void t86_종류만_적으면_지도_안에서_가운데에서_가까운_순서고_없으면_밖에서_찾는다() throws Exception {
		long farCafe = place(word + " 가", null, "CAFE", 10.05, 10);
		long nearByName = place(word + " 나 커피", null, "ETC", 10.01, 10);
		long outside = place(word + " 다", null, "CAFE", 10.2, 10);
		place(word + " 라", null, "FOOD", 10, 10);
		// 종류만 적으면 주소는 보지 않는다
		place(word + " 마", "커피로 1", "ETC", 10, 10);

		assertThat(search("커피", MAP)).containsExactly(nearByName, farCafe);
		// 범위 안에 없으면 밖에서 가운데 (10.3, 10)에서 가까운 순서
		assertThat(search("커피", "&south=10.25&west=9.9&north=10.35&east=10.1"))
				.startsWith(outside, farCafe, nearByName);
	}

	@Test
	void t87_근처는_현재_위치에서_없으면_지도_가운데에서_가까운_순서다() throws Exception {
		long atCenter = place(word + " 나", null, "CAFE", 10, 10);
		long atUser = place(word + " 다", null, "CAFE", 10.5, 10.5);
		long between = place(word + " 가", null, "CAFE", 10.3, 10.3);

		// 현재 위치에서 가까우면 지도 밖에 있어도 먼저 나온다
		assertThat(search("근처 커피숍", MAP + "&latitude=10.5&longitude=10.5")).startsWith(atUser, between, atCenter);
		assertThat(search("근처 커피숍", "&latitude=10.5&longitude=10.5")).startsWith(atUser, between, atCenter);
		assertThat(search("근처 커피숍", MAP)).startsWith(atCenter, between, atUser);
		// 위치 없이 찾으면 1단계와 같은 이름 순서
		assertThat(search("근처 " + word)).containsExactly(between, atCenter, atUser);
		assertThat(search(word + " 커피숍")).containsExactly(between, atCenter, atUser);

		Result onlyNear = send("근처 ", MAP);
		onlyNear.fails(400, "INVALID_INPUT");
		assertThat(onlyNear.body().at("/error/fieldErrors/0/reason").asString()).isEqualTo("무엇을 찾을지 적어 주세요");
	}

	@Test
	void t88_이름으로_찾으면_지도_범위_밖에_있어도_나온다() throws Exception {
		long outside = place(word + " 등대", null, "SIGHT", 20, 20);

		assertThat(search(word + " 등대", MAP)).containsExactly(outside);
		assertThat(search(word, MAP + "&latitude=10&longitude=10")).containsExactly(outside);
	}

	@Test
	void 가까운_순서도_15개씩_겹치지_않게_나온다() throws Exception {
		List<Long> byDistance = IntStream.range(0, 17)
				.mapToObj(i -> place(word, null, "CAFE", 10 + i * 0.001, 10))
				.toList();

		assertThat(search("근처 " + word, MAP)).containsExactlyElementsOf(byDistance.subList(0, 15));
		assertThat(send("근처 " + word, MAP).data("/hasNext").asBoolean()).isTrue();
		assertThat(search("근처 " + word, MAP + "&page=2")).containsExactlyElementsOf(byDistance.subList(15, 17));
	}

	@Test
	void 범위와_현재_위치를_일부만_보내거나_값이_틀리면_400이다() throws Exception {
		for (String extra : List.of("&south=9&west=9&north=11", "&latitude=10", "&longitude=10",
				"&south=11&west=9&north=9&east=11", "&south=9&west=11&north=11&east=9",
				"&south=-91&west=9&north=11&east=11", "&south=9&west=9&north=11&east=181",
				"&latitude=90.1&longitude=10", "&latitude=10&longitude=-180.1", "&latitude=NaN&longitude=10",
				"&latitude=Infinity&longitude=10", "&latitude=abc&longitude=10", "&south=abc&west=9&north=11&east=11")) {
			send("커피", extra).fails(400, "INVALID_INPUT");
		}
		send("커피", "&south=-90&west=-180&north=90&east=180").data("/items");
	}

	@Test
	void 뷰어는_위치를_보내도_403이고_현재_위치는_로그에_남지_않는다(CapturedOutput output) throws Exception {
		String location = "&latitude=33.4567891&longitude=126.1234567";
		send("근처 커피", location).data("/items");
		send("근처", location).fails(400, "INVALID_INPUT");
		send("커피", "&latitude=33.4567891").fails(400, "INVALID_INPUT");
		send("커피", "&latitude=33.4567891x&longitude=126.1234567").fails(400, "INVALID_INPUT");
		api.get(minsu, "/api/rooms/" + roomId + "/place-search?q={q}" + location, "근처 커피").fails(403, "FORBIDDEN");

		assertThat(output.getAll()).doesNotContain("33.4567891").doesNotContain("126.1234567");
	}

	@Test
	void 하이픈이_있는_주소로도_찾는다() throws Exception {
		long house = place(word + " 민박", "제주특별자치도 제주시 " + word + "길 92-17", "ETC", 10, 10);

		long other = place(word + " 펜션", "제주특별자치도 제주시 " + word + "길 921-7", "ETC", 10, 10);

		assertThat(search(word + "길 92-17")).containsExactly(house);
		assertThat(search(word + "길 921-7")).containsExactly(other);
	}

	private long place(String name, String address, String tagCode, double latitude, double longitude) {
		long id = data.publicPlace(name, name.replaceAll("[^\\p{L}\\p{N}]", ""), address, tagCode, true);
		jdbc.update("UPDATE public_places SET latitude = ?, longitude = ? WHERE id = ?", latitude, longitude, id);
		return id;
	}

	private Result send(String q, String extra) throws Exception {
		return api.get(younghee, "/api/rooms/" + roomId + "/place-search?q={q}" + extra, q);
	}

	private List<Long> search(String q) throws Exception {
		return search(q, "");
	}

	private List<Long> search(String q, String extra) throws Exception {
		return send(q, extra).data("/items").valueStream().map(item -> item.get("publicPlaceId").asLong()).toList();
	}
}
