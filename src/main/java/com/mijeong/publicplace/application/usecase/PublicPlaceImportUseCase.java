package com.mijeong.publicplace.application.usecase;

public interface PublicPlaceImportUseCase {

	/** 자료 하나를 끝까지 읽어 넣고, 새 자료에 없는 곳은 영업하지 않는 곳으로 바꾼다. 실패하면 아무것도 바뀌지 않는다. */
	ImportResult importFrom(PlaceSource source);

	/**
	 * @param read 자료에서 읽은 개수
	 * @param saved 업종을 골라 저장한 개수
	 * @param closed 이번 자료에 없어 영업하지 않는 곳으로 바뀐 개수
	 */
	record ImportResult(int read, int saved, int closed) {
	}

}
