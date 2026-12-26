package com.brackethub.team.dto.response;

import java.time.OffsetDateTime;

public record TeamResponse(
        long id,
        long sportId,
        String sportName,
        String name,
        String description,
        OffsetDateTime createdAt,
        OffsetDateTime archivedAt,
        long captainId,
        String captainUsername,
        int memberCount
) {
}
