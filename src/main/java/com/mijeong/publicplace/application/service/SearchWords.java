package com.mijeong.publicplace.application.service;

import com.mijeong.publicplace.application.port.PublicPlaceFinder.Word;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 검색어를 띄어 쓴 단어로 나눈 것 (08 API-22의 「2단계에서 더하는 것」).
 *
 * @param words 「근처」를 뺀 단어. 띄어쓰기는 없고, 기호는 번지에 쓰는 가운데 하이픈만 남긴다
 * @param near 「근처」를 적었는지
 */
record SearchWords(List<String> words, boolean near) {

	private static final Pattern SPACES = Pattern.compile("[\\s\\p{Z}]+");
	private static final Pattern NOT_ADDRESS = Pattern.compile("[^\\p{L}\\p{M}\\p{N}-]");
	private static final Pattern EDGE_HYPHENS = Pattern.compile("^-+|-+$");
	private static final String NEAR = "근처";
	/** 종류로 알아듣는 말과 그 태그. */
	private static final Map<String, String> TYPES = Map.of("카페", "CAFE", "커피숍", "CAFE", "커피", "CAFE",
			"맛집", "FOOD", "음식점", "FOOD", "식당", "FOOD", "명소", "SIGHT", "관광지", "SIGHT");

	static SearchWords of(String query) {
		List<String> all = SPACES.splitAsStream(query).map(SearchWords::clean).filter(word -> !word.isEmpty()).toList();
		List<String> words = all.stream().filter(word -> !word.equals(NEAR)).toList();
		return new SearchWords(words, words.size() < all.size());
	}

	/** 하이픈을 남기고 다른 기호를 뺀다. 주소의 92-17과 921-7을 다르게 봐야 하기 때문이다. */
	private static String clean(String word) {
		return EDGE_HYPHENS.matcher(NOT_ADDRESS.matcher(word).replaceAll("")).replaceAll("");
	}

	/** 단어를 붙인 것. 이름에서 검색어 전체를 찾을 때 쓴다. */
	String joined() {
		return SearchName.of(String.join("", words));
	}

	boolean onlyTypes() {
		return words.stream().allMatch(TYPES::containsKey);
	}

	/** @param withAddress 주소에서도 찾을지. 종류만 적었으면 찾지 않는다 */
	List<Word> toWords(boolean withAddress) {
		return words.stream()
				.map(word -> new Word(SearchName.of(word), withAddress ? addressOf(word) : null, TYPES.get(word)))
				.toList();
	}

	private static String addressOf(String word) {
		return word.equals("제주도") ? "제주" : word;
	}
}
