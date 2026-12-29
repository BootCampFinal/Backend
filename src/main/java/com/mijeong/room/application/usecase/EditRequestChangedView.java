package com.mijeong.room.application.usecase;

/** @param id 편집 권한 요청의 번호 */
public record EditRequestChangedView(long id, long version) {
}
