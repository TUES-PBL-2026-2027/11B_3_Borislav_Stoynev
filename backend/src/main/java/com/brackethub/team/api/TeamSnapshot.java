package com.brackethub.team.api;

import java.util.List;

public record TeamSnapshot(
        long id,
        long sportId,
        String name,
        boolean archived,
        long captainId,
        List<Long> memberIds
) {

    public boolean hasMember(long userId) {
        return memberIds.contains(userId);
    }
}
