package com.brackethub.team.entity;

import java.time.OffsetDateTime;

public record Team(
        long id,
        long sportId,
        String name,
        String description,
        OffsetDateTime createdAt,
        OffsetDateTime archivedAt
) {

    public boolean isArchived() {
        return archivedAt != null;
    }
}
