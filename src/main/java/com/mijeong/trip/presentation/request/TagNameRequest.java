package com.mijeong.trip.presentation.request;

import org.jspecify.annotations.Nullable;

/** 길이는 권한을 확인한 뒤에 domain의 Tag가 본다. */
public record TagNameRequest(@Nullable String name) {
}
