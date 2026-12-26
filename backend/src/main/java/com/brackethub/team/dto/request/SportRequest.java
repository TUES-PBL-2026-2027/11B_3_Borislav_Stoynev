package com.brackethub.team.dto.request;

import com.brackethub.util.Texts;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SportRequest(
        @NotBlank @Size(max = 80) String name
) {

    public SportRequest {
        name = Texts.strip(name);
    }
}
