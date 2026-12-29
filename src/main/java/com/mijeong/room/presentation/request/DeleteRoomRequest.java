package com.mijeong.room.presentation.request;

import jakarta.validation.constraints.NotNull;

/** {@code @NotNull}은 API 문서에 필수로 적히게 하는 표시다. 실제 검사는 권한을 확인한 뒤 domain의 Room이 한다. */
public record DeleteRoomRequest(@NotNull String name) {
}
