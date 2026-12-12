package com.writelikeme.dto;

public record GenerateResponse(
        String id,
        String previewUrl,
        String pdfUrl,
        int pageCount,
        String notice) {
}
