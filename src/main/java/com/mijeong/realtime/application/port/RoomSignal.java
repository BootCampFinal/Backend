package com.mijeong.realtime.application.port;

import java.util.List;

/** 화면에 보내는 하나뿐인 신호 (API-43). 일정과 메모 같은 내용은 넣지 않는다. */
public record RoomSignal(long version, List<Long> onlineMemberIds) {
}
