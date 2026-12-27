package com.brackethub.team.service;

import com.brackethub.auth.api.UserApi;
import com.brackethub.auth.api.UserSummary;
import com.brackethub.exception.custom.DuplicateResourceException;
import com.brackethub.exception.custom.InvalidRequestException;
import com.brackethub.exception.custom.InvalidStateException;
import com.brackethub.exception.custom.ResourceNotFoundException;
import com.brackethub.team.api.event.TeamInvitationCreatedEvent;
import com.brackethub.team.dto.response.InvitationResponse;
import com.brackethub.team.entity.Invitation;
import com.brackethub.team.entity.InvitationStatus;
import com.brackethub.team.entity.Sport;
import com.brackethub.team.entity.Team;
import com.brackethub.team.entity.TeamRole;
import com.brackethub.team.repository.InvitationRepository;
import com.brackethub.team.repository.TeamMemberRepository;
import com.brackethub.team.repository.TeamRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvitationService {

    private final InvitationRepository invitationRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository memberRepository;
    private final SportService sportService;
    private final TeamGuard teamGuard;
    private final UserApi userApi;
    private final ApplicationEventPublisher eventPublisher;

    public InvitationService(InvitationRepository invitationRepository,
        TeamRepository teamRepository,
        TeamMemberRepository memberRepository,
        SportService sportService,
        TeamGuard teamGuard,
        UserApi userApi,
        ApplicationEventPublisher eventPublisher) {
        this.invitationRepository = invitationRepository;
        this.teamRepository = teamRepository;
        this.memberRepository = memberRepository;
        this.sportService = sportService;
        this.teamGuard = teamGuard;
        this.userApi = userApi;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public InvitationResponse invite(long captainId, long teamId, String username) {
        Team team = teamGuard.lockTeam(teamId);
        teamGuard.requireCaptain(teamId, captainId);
        teamGuard.requireRosterUnlocked(team);
        UserSummary invitedUser = userApi.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (invitedUser.id() == captainId) {
            throw new InvalidRequestException("You cannot invite yourself");
        }
        if (memberRepository.find(teamId, invitedUser.id()).isPresent()) {
            throw new InvalidStateException("The user is already a member of this team");
        }
        if (teamRepository.existsActiveTeamOfUserInSport(invitedUser.id(), team.sportId())) {
            throw new InvalidStateException("The user is already a member of an active team in this sport");
        }
        if (invitationRepository.existsPending(teamId, invitedUser.id())) {
            throw new DuplicateResourceException("The user already has a pending invitation to this team");
        }
        long invitationId = invitationRepository.insert(teamId, invitedUser.id(), captainId);
        eventPublisher.publishEvent(new TeamInvitationCreatedEvent(invitedUser.id(), team.name()));
        return toResponses(List.of(getInvitation(invitationId))).getFirst();
    }

    @Transactional(readOnly = true)
    public List<InvitationResponse> getMyInvitations(long userId) {
        return toResponses(invitationRepository.findPendingByInvitedUserId(userId));
    }

    @Transactional(readOnly = true)
    public List<InvitationResponse> getTeamInvitations(long captainId, long teamId) {
        teamGuard.getTeam(teamId);
        teamGuard.requireCaptain(teamId, captainId);
        return toResponses(invitationRepository.findPendingByTeamId(teamId));
    }

    @Transactional
    public void accept(long userId, long invitationId) {
        Invitation invitation = getReceivedInvitation(userId, invitationId);
        Team team = teamGuard.lockTeam(invitation.teamId());
        userApi.lockUser(userId);
        answer(invitationId, InvitationStatus.ACCEPTED);
        teamGuard.requireRosterUnlocked(team);
        if (teamRepository.existsActiveTeamOfUserInSport(userId, team.sportId())) {
            throw new InvalidStateException("You are already a member of an active team in this sport");
        }
        memberRepository.insert(team.id(), userId, TeamRole.MEMBER);
    }

    @Transactional
    public void reject(long userId, long invitationId) {
        getReceivedInvitation(userId, invitationId);
        answer(invitationId, InvitationStatus.REJECTED);
    }

    private Invitation getInvitation(long invitationId) {
        return invitationRepository.findById(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));
    }

    private Invitation getReceivedInvitation(long userId, long invitationId) {
        Invitation invitation = getInvitation(invitationId);
        if (invitation.invitedUserId() != userId) {
            throw new ResourceNotFoundException("Invitation not found");
        }
        return invitation;
    }

    private void answer(long invitationId, InvitationStatus status) {
        if (invitationRepository.answerPending(invitationId, status) == 0) {
            throw new InvalidStateException("The invitation has already been answered");
        }
    }

    private List<InvitationResponse> toResponses(List<Invitation> invitations) {
        Set<Long> userIds = invitations.stream()
                .flatMap(invitation -> Stream.of(invitation.invitedUserId(), invitation.invitedByUserId()))
                .collect(Collectors.toSet());
        Set<Long> teamIds = invitations.stream()
                .map(Invitation::teamId)
                .collect(Collectors.toSet());
        Map<Long, String> usernames = userApi.findUsernames(userIds);
        Map<Long, Team> teams = teamRepository.findAllByIds(teamIds).stream()
                .collect(Collectors.toMap(Team::id, team -> team));
        Map<Long, String> sportNames = sportService.listSports().stream()
                .collect(Collectors.toMap(Sport::id, Sport::name));
        return invitations.stream()
                .map(invitation -> {
                    Team team = teams.get(invitation.teamId());
                    return new InvitationResponse(
                            invitation.id(),
                            team.id(),
                            team.name(),
                            sportNames.get(team.sportId()),
                            usernames.get(invitation.invitedUserId()),
                            usernames.get(invitation.invitedByUserId()),
                            invitation.status(),
                            invitation.createdAt()
                    );
                })
                .toList();
    }
}
