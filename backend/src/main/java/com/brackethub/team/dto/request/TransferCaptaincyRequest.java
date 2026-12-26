package com.brackethub.team.dto.request;

import jakarta.validation.constraints.NotNull;

public record TransferCaptaincyRequest(
        @NotNull Long userId
) {
}
