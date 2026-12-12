package com.writelikeme.entity;

import java.time.Instant;

public record Assignment(
        String id,
        String title,
        String content,
        String pageStyle,
        Instant createdAt) {
}
