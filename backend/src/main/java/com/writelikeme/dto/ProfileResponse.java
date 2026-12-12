package com.writelikeme.dto;

public record ProfileResponse(
        String name,
        String email,
        String phone,
        String website,
        String linkedinUrl,
        String githubUrl,
        String photoUrl) {
}
