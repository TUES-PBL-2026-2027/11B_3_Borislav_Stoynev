package com.brackethub.team.service;

import com.brackethub.exception.custom.AccessDeniedException;
import com.brackethub.exception.custom.InvalidStateException;
import com.brackethub.exception.custom.ResourceNotFoundException;
import com.brackethub.team.api.TeamParticipationPolicy;
import com.brackethub.team.entity.Team;
import com.brackethub.team.entity.TeamMember;
import com.brackethub.team.repository.TeamMemberRepository;
import com.brackethub.team.repository.TeamRepository;
import org.springframework.stereotype.Component;

@Component
public class TeamGuard {

    private final TeamRepository teamRepository;
    private final TeamMemberRepository memberRepository;
    private final TeamParticipationPolicy participationPolicy;

    public TeamGuard(TeamRepository teamRepository,
        TeamMemberRepository memberRepository,
        TeamParticipationPolicy participationPolicy) {
        this.teamRepository = teamRepository;
        this.memberRepository = memberRepository;
        this.participationPolicy = participationPolicy;
    }

    public Team getTeam(long teamId) {
        return teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
    }

    public Team lockTeam(long teamId) {
        return teamRepository.lockById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
    }

    public void requireCaptain(long teamId, long userId) {
        boolean captain = memberRepository.find(teamId, userId)
                .map(TeamMember::isCaptain)
                .orElse(false);
        if (!captain) {
            throw new AccessDeniedException("Only the team captain can perform this action");
        }
    }

    public void requireNotArchived(Team team) {
        if (team.isArchived()) {
            throw new InvalidStateException("An archived team cannot be changed");
        }
    }

    public void requireRosterUnlocked(Team team) {
        requireNotArchived(team);
        if (participationPolicy.isInActiveTournament(team.id())) {
            throw new InvalidStateException("The roster is locked while the team plays in an active tournament");
        }
    }
}
