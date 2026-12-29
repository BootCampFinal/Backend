package com.mijeong.publicplace.application.port;

import com.mijeong.publicplace.application.usecase.PlaceSource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface PublicPlaceStore {

	/** 이 자료가 한 곳도 없는가. 영업하지 않는 곳도 있는 것으로 친다. */
	boolean isEmpty(PlaceSource source);

	/** 처음 보는 번호는 넣고, 있는 번호는 덮어쓴다. */
	void saveAll(PlaceSource source, List<NewPublicPlace> places, LocalDateTime syncedAt);

	/** 이번에 저장하지 않은 곳을 영업하지 않는 곳으로 바꾸고 그 개수를 돌려준다. */
	int closeNotSyncedAt(PlaceSource source, LocalDateTime syncedAt);

	record NewPublicPlace(String key, String name, String searchName, String address, BigDecimal latitude,
			BigDecimal longitude, String tagCode) {
	}

}
