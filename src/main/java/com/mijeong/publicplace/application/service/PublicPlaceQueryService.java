package com.mijeong.publicplace.application.service;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.global.error.FieldError;
import com.mijeong.publicplace.application.port.PublicPlaceFinder;
import com.mijeong.publicplace.application.usecase.PublicPlacePage;
import com.mijeong.publicplace.application.usecase.PublicPlaceQueryUseCase;
import com.mijeong.publicplace.application.usecase.PublicPlaceView;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class PublicPlaceQueryService implements PublicPlaceQueryUseCase {

	private static final int QUERY_MAX = 50;
	private static final int PAGE_SIZE = 15;

	private final PublicPlaceFinder publicPlaceFinder;

	@Override
	public PublicPlacePage search(@Nullable String query, @Nullable Integer page) {
		String text = query == null ? "" : query.strip();
		if (text.codePointCount(0, text.length()) > QUERY_MAX) {
			throw invalid("q", "검색어는 50자까지입니다.");
		}
		String searchName = SearchName.of(text);
		if (searchName.isEmpty()) {
			throw invalid("q", "검색어를 입력해 주세요.");
		}
		int number = page == null ? 1 : page;
		if (number < 1) {
			throw invalid("page", "쪽 번호는 1부터입니다.");
		}
		// 하나 더 읽어 다음 쪽이 있는지 안다
		List<PublicPlaceView> found = publicPlaceFinder.search(searchName, (number - 1L) * PAGE_SIZE, PAGE_SIZE + 1);
		return new PublicPlacePage(found.stream().limit(PAGE_SIZE).toList(), found.size() > PAGE_SIZE);
	}

	@Override
	public PublicPlaceView get(long publicPlaceId) {
		return publicPlaceFinder.find(publicPlaceId)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}

	private static BusinessException invalid(String field, String reason) {
		return BusinessException.invalidInput(List.of(new FieldError(field, reason)));
	}
}
