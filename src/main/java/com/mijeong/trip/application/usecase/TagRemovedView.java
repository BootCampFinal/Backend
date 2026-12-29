package com.mijeong.trip.application.usecase;

/** 태그 삭제는 되돌릴 수 없어 회의실의 새 버전만 있다. */
public record TagRemovedView(long version) {
}
