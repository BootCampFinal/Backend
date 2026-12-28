package com.mijeong.publicplace.infrastructure.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mijeong.publicplace.application.port.SourcePlace;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StoreCsvReaderTest {

	private static final String HEADER = "\"상가업소번호\",\"상호명\",\"지점명\",\"상권업종소분류코드\",\"시도코드\",\"시도명\","
			+ "\"지번주소\",\"도로명주소\",\"경도\",\"위도\"\n";
	private static final String JEJU_ROW = "\"MA1\",\"돈사돈\",\"2호점\",\"I20107\",\"50\",\"제주특별자치도\","
			+ "\"제주시 1\",\"제주시 길 1, 2층\",126.5255804,33.5127645\n";

	@TempDir
	private Path dir;

	@Test
	void 이름과_지점명을_잇고_쉼표가_든_주소를_한_칸으로_읽는다() throws IOException {
		assertThat(read(HEADER + JEJU_ROW, StandardCharsets.UTF_8).readAll()).containsExactly(new SourcePlace("MA1",
				"돈사돈2호점", "제주시 길 1, 2층", new BigDecimal("33.5127645"), new BigDecimal("126.5255804"), "I20107"));
	}

	@Test
	void 도로명주소가_없으면_지번주소를_쓴다() throws IOException {
		assertThat(read(HEADER + JEJU_ROW.replace("제주시 길 1, 2층", ""), StandardCharsets.UTF_8).readAll())
				.extracting(SourcePlace::address).containsExactly("제주시 1");
	}

	@Test
	void 제주가_아닌_자료가_섞이면_멈춘다() {
		String busan = JEJU_ROW.replace("\"50\",\"제주특별자치도\"", "\"26\",\"부산광역시\"");
		assertThatThrownBy(() -> read(HEADER + JEJU_ROW + busan, StandardCharsets.UTF_8).readAll())
				.hasMessageContaining("제주가 아닌 자료").hasMessageContaining("부산광역시");
	}

	@Test
	void 줄_중간에서_잘린_파일이면_멈춘다() {
		assertThatThrownBy(() -> read(HEADER + JEJU_ROW + "\"MA2\",\"잘린", StandardCharsets.UTF_8).readAll())
				.isInstanceOf(RuntimeException.class);
		assertThatThrownBy(() -> read(HEADER + JEJU_ROW + "\"MA2\",\"잘린 가게\"", StandardCharsets.UTF_8).readAll())
				.hasMessageContaining("잘렸을 수 있습니다");
	}

	@Test
	void UTF_8이_아니거나_파일이_없으면_멈춘다() {
		assertThatThrownBy(() -> read(HEADER + JEJU_ROW, Charset.forName("MS949")).readAll())
				.isInstanceOf(RuntimeException.class);
		assertThatThrownBy(() -> new StoreCsvReader(dir.resolve("없음.csv").toString()).readAll())
				.isInstanceOf(RuntimeException.class);
		assertThatThrownBy(() -> new StoreCsvReader("").readAll()).hasMessageContaining("--import.file");
	}

	private StoreCsvReader read(String csv, Charset charset) throws IOException {
		return new StoreCsvReader(Files.writeString(dir.resolve("store.csv"), csv, charset).toString());
	}

}
