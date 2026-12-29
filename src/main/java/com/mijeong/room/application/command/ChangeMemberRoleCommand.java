package com.mijeong.room.application.command;

import org.jspecify.annotations.Nullable;

/** role은 권한을 확인한 뒤에 검사하므로 적은 그대로 받는다. */
public record ChangeMemberRoleCommand(long roomId, long userId, long memberId, @Nullable String role) {
}
