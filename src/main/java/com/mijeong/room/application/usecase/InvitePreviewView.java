package com.mijeong.room.application.usecase;

/** 로그인하지 않은 사람도 보므로 회의실 이름만 담는다. */
public record InvitePreviewView(String roomName) {
}
