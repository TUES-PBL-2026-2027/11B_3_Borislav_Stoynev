package com.brackethub.tournament.dto.request;

import com.brackethub.util.Texts;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

public record TournamentDetailsRequest(
        @Size(max = 2000) String description,
        @NotNull OffsetDateTime plannedStartAt
) {

    public TournamentDetailsRequest {
        description = Texts.stripToNull(description);
    }
}
