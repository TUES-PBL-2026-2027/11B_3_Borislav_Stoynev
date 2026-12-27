package com.brackethub.tournament.dto.request;

import jakarta.validation.constraints.NotNull;

public record RegistrationRequest(
        @NotNull Long teamId
) {
}
