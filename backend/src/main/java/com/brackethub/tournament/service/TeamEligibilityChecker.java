package com.brackethub.tournament.service;

import com.brackethub.exception.custom.InvalidStateException;
import com.brackethub.team.api.TeamSnapshot;
import com.brackethub.tournament.entity.Tournament;
import org.springframework.stereotype.Component;

@Component
public class TeamEligibilityChecker {

    public void check(Tournament tournament, TeamSnapshot team) {
        if (team.archived()) {
            throw new InvalidStateException("Team " + team.name() + " is archived");
        }
        if (team.sportId() != tournament.sportId()) {
            throw new InvalidStateException("Team " + team.name() + " plays a different sport");
        }
        if (!tournament.acceptsTeamSize(team.memberIds().size())) {
            throw new InvalidStateException("Team " + team.name() + " must have between "
                    + tournament.minTeamSize() + " and " + tournament.maxTeamSize() + " members");
        }
        if (team.hasMember(tournament.organizerId())) {
            throw new InvalidStateException("The organizer cannot play in their own tournament");
        }
    }
}
