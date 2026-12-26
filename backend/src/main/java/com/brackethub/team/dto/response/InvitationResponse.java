package com.brackethub.team.dto.response;

import com.brackethub.team.entity.InvitationStatus;
import java.time.OffsetDateTime;

public record InvitationResponse(
        long id,
        long teamId,
        String teamName,
        String sportName,
        String invitedUsername,
        String invitedByUsername,
        InvitationStatus status,
        OffsetDateTime createdAt
) {
}
