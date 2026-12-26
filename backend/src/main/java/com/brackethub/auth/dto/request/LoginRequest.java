package com.brackethub.auth.dto.request;

import com.brackethub.util.Texts;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank String email,
        @NotBlank String password
) {

    public LoginRequest {
        email = Texts.strip(email);
    }
}