package com.mijeong.publicplace.application.service;

/** 검색용 이름. 넣을 때와 찾을 때 같은 규칙을 써야 하므로 여기에만 둔다. 대소문자는 DB가 구분하지 않는다. */
final class SearchName {

	private SearchName() {
	}

	/** 띄어쓰기와 기호를 뺀다. 남는 글자가 없으면 빈 글자다. */
	static String of(String name) {
		return name.replaceAll("[^\\p{L}\\p{M}\\p{N}]", "");
	}

}
