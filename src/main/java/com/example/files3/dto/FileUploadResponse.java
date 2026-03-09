package com.example.files3.dto;

public record FileUploadResponse(
        String fileName,
        String key,
        String fileUrl,
        String message
) {
}
