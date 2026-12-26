package com.brackethub.team.entity;

import java.time.OffsetDateTime;

public record Invitation(
        long id,
        long teamId,
        long invitedUserId,
        long invitedByUserId,
        InvitationStatus status,
        OffsetDateTime createdAt,
        OffsetDateTime respondedAt
) {
}
