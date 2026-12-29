package com.mijeong.trip.application.usecase;

import java.util.List;

/** @param skippedFields 더 나중에 고친 사람이 있어 저장하지 않은 칸 */
public record PlanItemEditedView(long id, long version, List<String> skippedFields) {
}
