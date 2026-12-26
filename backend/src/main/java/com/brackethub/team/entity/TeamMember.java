package com.brackethub.team.entity;

import java.time.OffsetDateTime;

public record TeamMember(
        long teamId,
        long userId,
        TeamRole role,
        OffsetDateTime joinedAt
) {

    public boolean isCaptain() {
        return role == TeamRole.CAPTAIN;
    }
}
