package com.brackethub.team.service;

import com.brackethub.exception.custom.InvalidRequestException;
import com.brackethub.exception.custom.InvalidStateException;
import com.brackethub.exception.custom.ResourceNotFoundException;
import com.brackethub.team.entity.Team;
import com.brackethub.team.entity.TeamMember;
import com.brackethub.team.entity.TeamRole;
import com.brackethub.team.repository.TeamMemberRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MembershipService {

    private final TeamMemberRepository memberRepository;
    private final TeamGuard teamGuard;

    public MembershipService(TeamMemberRepository memberRepository, TeamGuard teamGuard) {
        this.memberRepository = memberRepository;
        this.teamGuard = teamGuard;
    }

    @Transactional
    public void removeMember(long captainId, long teamId, long memberId) {
        Team team = teamGuard.lockTeam(teamId);
        teamGuard.requireCaptain(teamId, captainId);
        teamGuard.requireRosterUnlocked(team);
        if (memberId == captainId) {
            throw new InvalidRequestException("You cannot remove yourself from the team");
        }
        getMember(teamId, memberId);
        memberRepository.delete(teamId, memberId);
    }

    @Transactional
    public void leaveTeam(long userId, long teamId) {
        Team team = teamGuard.lockTeam(teamId);
        TeamMember member = getMember(teamId, userId);
        teamGuard.requireRosterUnlocked(team);
        if (member.isCaptain()) {
            throw new InvalidStateException("The captain must transfer the captaincy before leaving the team");
        }
        memberRepository.delete(teamId, userId);
    }

    @Transactional
    public void transferCaptaincy(long captainId, long teamId, long newCaptainId) {
        Team team = teamGuard.lockTeam(teamId);
        teamGuard.requireCaptain(teamId, captainId);
        teamGuard.requireRosterUnlocked(team);
        if (newCaptainId == captainId) {
            throw new InvalidRequestException("You are already the captain of this team");
        }
        getMember(teamId, newCaptainId);
        memberRepository.updateRole(teamId, captainId, TeamRole.MEMBER);
        memberRepository.updateRole(teamId, newCaptainId, TeamRole.CAPTAIN);
    }

    private TeamMember getMember(long teamId, long userId) {
        return memberRepository.find(teamId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("The user is not a member of this team"));
    }
}
