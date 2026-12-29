package com.mijeong.publicplace.application.port;

import com.mijeong.publicplace.application.usecase.PublicPlaceView;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface PublicPlaceFinder {

	/** 영업하는 곳만 찾는다. */
	List<PublicPlaceView> search(Condition condition, long offset, int limit);

	/** 조건의 범위 안에 영업하는 곳이 하나라도 있는지. */
	boolean exists(Condition condition);

	Optional<PublicPlaceView> find(long publicPlaceId);

	/**
	 * 이름에 name이 들어 있거나, 모든 단어가 저마다 맞는 곳을 찾는다. 모든 글자는 SearchName으로 띄어쓰기와 기호를 뺀 것이다.
	 *
	 * @param area 이 범위 안에서만 찾는다. 없으면 어디든 찾는다
	 * @param near 여기서 가까운 순서로 보낸다. 없으면 name으로 시작하는 이름을 먼저, 그다음 이름 순서다
	 */
	record Condition(String name, List<Word> words, @Nullable Area area, @Nullable Point near) {
	}

	/**
	 * 단어 하나. 이름, 주소, 종류 중 하나에 맞으면 된다.
	 *
	 * @param address 주소에서 찾을 말. 없으면 주소는 보지 않는다
	 * @param tagCode 종류를 뜻하는 말이면 그 태그
	 */
	record Word(String text, @Nullable String address, @Nullable String tagCode) {
	}

	record Area(double south, double west, double north, double east) {
	}

	record Point(double latitude, double longitude) {

		@Override
		public String toString() {
			return "Point"; // 현재 위치일 수 있다
		}
	}
}
