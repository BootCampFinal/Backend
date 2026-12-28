package com.mijeong.trip.presentation.request;

import org.jspecify.annotations.Nullable;

/** 길이는 권한을 확인한 뒤에 domain의 Folder가 본다. */
public record FolderNameRequest(@Nullable String name) {
}
