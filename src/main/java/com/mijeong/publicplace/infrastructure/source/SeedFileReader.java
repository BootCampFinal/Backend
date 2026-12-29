package com.mijeong.publicplace.infrastructure.source;

import com.mijeong.publicplace.application.port.PlaceSeedReader;
import com.mijeong.publicplace.application.usecase.PlaceSource;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.GZIPInputStream;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** 상가정보와 TourAPI에서 쓸 곳만 골라 압축해 둔 파일을 읽는다. */
@Component
class SeedFileReader implements PlaceSeedReader {

	private static final ClassPathResource FILE = new ClassPathResource("data/jeju-places.csv.gz");
	private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get();

	@Override
	public List<SeedPlace> readAll() {
		try (Reader reader = new InputStreamReader(new GZIPInputStream(FILE.getInputStream()), StandardCharsets.UTF_8);
				CSVParser parser = FORMAT.parse(reader)) {
			return parser.stream().map(SeedFileReader::toSeed).toList();
		}
		catch (IOException e) {
			throw new UncheckedIOException("장소 자료 파일을 읽지 못했습니다: " + FILE.getPath(), e);
		}
	}

	private static SeedPlace toSeed(CSVRecord row) {
		String address = row.get("address");
		return new SeedPlace(PlaceSource.valueOf(row.get("source")), row.get("source_key"), row.get("name"),
				address.isEmpty() ? null : address, new BigDecimal(row.get("latitude")),
				new BigDecimal(row.get("longitude")), row.get("tag_code"));
	}
}
