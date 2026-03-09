package com.example.files3.exception;

import java.time.Instant;

public record ApiError(
        String code,
        String message,
        Instant timestamp
) {
}
