package com.brackethub.tournament.dto.request;

import java.time.OffsetDateTime;

public record MatchScheduleRequest(
        OffsetDateTime scheduledAt
) {
}
