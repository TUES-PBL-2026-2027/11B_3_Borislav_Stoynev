package com.brackethub.tournament.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record MatchResultRequest(
        @NotNull @PositiveOrZero Integer scoreA,
        @NotNull @PositiveOrZero Integer scoreB
) {
}
