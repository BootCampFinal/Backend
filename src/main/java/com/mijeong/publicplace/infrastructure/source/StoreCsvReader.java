package com.mijeong.publicplace.infrastructure.source;

import com.mijeong.publicplace.application.port.PlaceSourceReader;
import com.mijeong.publicplace.application.port.SourcePlace;
import com.mijeong.publicplace.application.usecase.PlaceSource;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 내려받은 소상공인 상가정보 CSV를 읽는다. */
@Component
class StoreCsvReader implements PlaceSourceReader {

	private static final String JEJU = "50";
	private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get();

	private final String file;

	StoreCsvReader(@Value("${import.file:}") String file) {
		this.file = file;
	}

	@Override
	public PlaceSource source() {
		return PlaceSource.STORE;
	}

	@Override
	public List<SourcePlace> readAll() {
		if (file.isBlank()) {
			throw new IllegalStateException("상가정보 CSV의 위치를 --import.file로 알려 주세요");
		}
		List<SourcePlace> places = new ArrayList<>();
		try (Reader reader = Files.newBufferedReader(Path.of(file)); CSVParser parser = FORMAT.parse(reader)) {
			for (CSVRecord row : parser) {
				if (!row.isConsistent()) {
					throw new IllegalStateException(row.getRecordNumber() + "번째 자료의 칸 수가 다릅니다. 파일이 잘렸을 수 있습니다");
				}
				if (!row.get("시도코드").equals(JEJU)) {
					throw new IllegalStateException("제주가 아닌 자료가 있어 멈췄습니다: " + row.get("시도명"));
				}
				places.add(toPlace(row));
			}
		}
		catch (IOException e) {
			throw new UncheckedIOException("상가정보 CSV를 읽지 못했습니다. UTF-8 파일인지 확인해 주세요", e);
		}
		return places;
	}

	private static SourcePlace toPlace(CSVRecord row) {
		String road = row.get("도로명주소").strip();
		// 지점명을 띄어 붙이면 「씨유서귀포자」, 「구리점」처럼 잘못 나뉜 이름이 어색해져서 그대로 잇는다
		return new SourcePlace(row.get("상가업소번호"), row.get("상호명").strip() + row.get("지점명").strip(),
				road.isEmpty() ? row.get("지번주소").strip() : road, new BigDecimal(row.get("위도")),
				new BigDecimal(row.get("경도")), row.get("상권업종소분류코드"));
	}

}
