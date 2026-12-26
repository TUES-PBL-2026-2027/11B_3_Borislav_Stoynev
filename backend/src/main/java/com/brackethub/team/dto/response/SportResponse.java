package com.brackethub.team.dto.response;

import com.brackethub.team.entity.Sport;

public record SportResponse(
        long id,
        String name
) {

    public static SportResponse from(Sport sport) {
        return new SportResponse(sport.id(), sport.name());
    }
}
