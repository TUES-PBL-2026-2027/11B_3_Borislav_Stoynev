package com.brackethub.auth.dto.request;

import com.brackethub.util.Texts;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(min = 3, max = 40) String username,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank String password
) {

    public RegisterRequest {
        username = Texts.strip(username);
        email = Texts.strip(email);
    }
}