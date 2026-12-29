package com.mijeong.publicplace.application.usecase;

public interface PublicPlaceSeedUseCase {

	/**
	 * 없거나 몇 곳뿐인 자료만 레포에 함께 둔 것으로 채운다. 이미 채운 자료는 건드리지 않는다.
	 *
	 * @return 넣은 개수. 채울 것이 없으면 0
	 */
	int fillEmpty();
}
