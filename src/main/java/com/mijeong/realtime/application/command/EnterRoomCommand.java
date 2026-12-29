package com.mijeong.realtime.application.command;

public record EnterRoomCommand(long roomId, long userId, long memberId, String connectionId) {
}
