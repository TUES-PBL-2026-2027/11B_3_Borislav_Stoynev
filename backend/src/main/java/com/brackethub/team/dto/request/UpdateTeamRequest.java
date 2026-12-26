package com.brackethub.team.dto.request;

import com.brackethub.util.Texts;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateTeamRequest(
        @NotBlank @Size(max = 80) String name,
        @Size(max = 1000) String description
) {

    public UpdateTeamRequest {
        name = Texts.strip(name);
        description = Texts.stripToNull(description);
    }
}
