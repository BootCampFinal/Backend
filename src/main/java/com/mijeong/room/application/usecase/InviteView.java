package com.mijeong.room.application.usecase;

import org.jspecify.annotations.Nullable;

/** 만료되었으면 code가 없다. */
public record InviteView(@Nullable String code, boolean expired, String linkRole) {

	/** 코드가 로그에 찍히지 않게 한다. */
	@Override
	public String toString() {
		return "InviteView[expired=" + expired + ", linkRole=" + linkRole + "]";
	}
}
