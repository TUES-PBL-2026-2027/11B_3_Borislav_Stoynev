package com.brackethub.team.dto.response;

import com.brackethub.team.entity.TeamRole;

public record MyTeamResponse(
        long id,
        String name,
        long sportId,
        String sportName,
        boolean archived,
        TeamRole role
) {
}
