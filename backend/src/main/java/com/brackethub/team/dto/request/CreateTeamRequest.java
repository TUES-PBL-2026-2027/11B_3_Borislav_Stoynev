package com.brackethub.team.dto.request;

import com.brackethub.util.Texts;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateTeamRequest(
        @NotNull Long sportId,
        @NotBlank @Size(max = 80) String name,
        @Size(max = 1000) String description
) {

    public CreateTeamRequest {
        name = Texts.strip(name);
        description = Texts.stripToNull(description);
    }
}
