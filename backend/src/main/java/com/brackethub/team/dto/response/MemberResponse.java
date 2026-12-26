package com.brackethub.team.dto.response;

import com.brackethub.team.entity.TeamRole;
import java.time.OffsetDateTime;

public record MemberResponse(
        long userId,
        String username,
        TeamRole role,
        OffsetDateTime joinedAt
) {
}
