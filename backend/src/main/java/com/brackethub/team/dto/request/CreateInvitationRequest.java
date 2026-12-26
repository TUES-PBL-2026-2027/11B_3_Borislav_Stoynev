package com.brackethub.team.dto.request;

import com.brackethub.util.Texts;
import jakarta.validation.constraints.NotBlank;

public record CreateInvitationRequest(
        @NotBlank String username
) {

    public CreateInvitationRequest {
        username = Texts.strip(username);
    }
}
