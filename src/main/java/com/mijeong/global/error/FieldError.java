package com.mijeong.global.error;

/** 어느 칸이 왜 틀렸는지. */
public record FieldError(String field, String reason) {
}
