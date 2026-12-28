package com.mijeong.publicplace.application.port;

import com.mijeong.publicplace.application.usecase.PlaceSource;
import java.util.List;

public interface PlaceSourceReader {

	PlaceSource source();

	/** 끝까지 읽는다. 다 읽지 못했거나 제주가 아닌 자료가 섞였으면 예외를 던진다. */
	List<SourcePlace> readAll();

}
