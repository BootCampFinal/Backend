package com.mijeong.publicplace.application.port;

import com.mijeong.publicplace.application.usecase.PublicPlaceView;
import java.util.List;
import java.util.Optional;

public interface PublicPlaceFinder {

	/** @param searchName SearchName으로 띄어쓰기와 기호를 뺀 검색어 */
	List<PublicPlaceView> search(String searchName, long offset, int limit);

	Optional<PublicPlaceView> find(long publicPlaceId);
}
