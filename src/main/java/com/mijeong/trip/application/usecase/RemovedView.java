package com.mijeong.trip.application.usecase;

/** @param undoId 되돌릴 때 쓰는 삭제 기록 번호 */
public record RemovedView(long undoId, long version) {
}
