package com.mijeong.room.application.usecase;

import java.util.List;

/**
 * @param movedItemCount 기간이 줄거나 없어져 날짜 미정 칸으로 옮긴 일정 항목 수
 * @param skippedFields 더 나중에 고친 사람이 있어 저장하지 않은 칸
 */
public record RoomEditedView(long id, long version, int movedItemCount, List<String> skippedFields) {
}
