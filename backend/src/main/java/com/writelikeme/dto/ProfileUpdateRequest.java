package com.writelikeme.dto;

public record ProfileUpdateRequest(
        String name,
        String phone,
        String website,
        String linkedinUrl,
        String githubUrl) {
}
