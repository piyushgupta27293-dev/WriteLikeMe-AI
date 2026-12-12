package com.writelikeme.entity;

public record UserAccount(
        String email,
        String name,
        String phone,
        String website,
        String linkedinUrl,
        String githubUrl,
        String photoPath,
        String passwordSalt,
        String passwordHash) {
}
