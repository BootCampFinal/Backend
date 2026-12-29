package com.mijeong.room.application.command;

import org.jspecify.annotations.Nullable;

/** approve는 권한을 확인한 뒤에 검사하므로 적은 그대로 받는다. */
public record DecideEditRequestCommand(long roomId, long userId, long requestId, @Nullable Boolean approve) {
}
