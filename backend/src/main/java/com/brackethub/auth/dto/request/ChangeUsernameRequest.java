package com.brackethub.auth.dto.request;

import com.brackethub.util.Texts;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangeUsernameRequest(
        @NotBlank @Size(min = 3, max = 40) String username
) {

    public ChangeUsernameRequest {
        username = Texts.strip(username);
    }
}
