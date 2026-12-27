package com.brackethub.team.service;

import com.brackethub.auth.api.UserApi;
import com.brackethub.exception.custom.DuplicateResourceException;
import com.brackethub.exception.custom.InvalidStateException;
import com.brackethub.team.api.TeamParticipationPolicy;
import com.brackethub.team.dto.response.MemberResponse;
import com.brackethub.team.dto.response.MyTeamResponse;
import com.brackethub.team.dto.response.TeamResponse;
import com.brackethub.team.entity.Sport;
import com.brackethub.team.entity.Team;
import com.brackethub.team.entity.TeamMember;
import com.brackethub.team.entity.TeamRole;
import com.brackethub.team.repository.InvitationRepository;
import com.brackethub.team.repository.TeamMemberRepository;
import com.brackethub.team.repository.TeamRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeamService {

    private final TeamRepository teamRepository;
    private final TeamMemberRepository memberRepository;
    private final InvitationRepository invitationRepository;
    private final SportService sportService;
    private final TeamGuard teamGuard;
    private final TeamParticipationPolicy participationPolicy;
    private final UserApi userApi;

    public TeamService(TeamRepository teamRepository,
        TeamMemberRepository memberRepository,
        InvitationRepository invitationRepository,
        SportService sportService,
        TeamGuard teamGuard,
        TeamParticipationPolicy participationPolicy,
        UserApi userApi) {
        this.teamRepository = teamRepository;
        this.memberRepository = memberRepository;
        this.invitationRepository = invitationRepository;
        this.sportService = sportService;
        this.teamGuard = teamGuard;
        this.participationPolicy = participationPolicy;
        this.userApi = userApi;
    }

    @Transactional
    public TeamResponse createTeam(long userId, long sportId, String name, String description) {
        Sport sport = sportService.getSport(sportId);
        userApi.lockUser(userId);
        if (teamRepository.existsActiveTeamOfUserInSport(userId, sport.id())) {
            throw new InvalidStateException("You are already a member of an active team in this sport");
        }
        if (teamRepository.existsByName(sport.id(), name)) {
            throw new DuplicateResourceException("A team with this name already exists in this sport");
        }
        long teamId = teamRepository.insert(sport.id(), name, description);
        memberRepository.insert(teamId, userId, TeamRole.CAPTAIN);
        return getTeam(teamId);
    }

    @Transactional(readOnly = true)
    public TeamResponse getTeam(long teamId) {
        Team team = teamGuard.getTeam(teamId);
        List<TeamMember> members = memberRepository.findByTeamId(teamId);
        TeamMember captain = members.stream()
                .filter(TeamMember::isCaptain)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Team " + teamId + " has no captain"));
        String captainUsername = userApi.findUsernames(List.of(captain.userId())).get(captain.userId());
        return new TeamResponse(
                team.id(),
                team.sportId(),
                sportService.getSport(team.sportId()).name(),
                team.name(),
                team.description(),
                team.createdAt(),
                team.archivedAt(),
                captain.userId(),
                captainUsername,
                members.size()
        );
    }

    @Transactional(readOnly = true)
    public List<MyTeamResponse> getMyTeams(long userId) {
        Map<Long, TeamRole> roles = memberRepository.findByUserId(userId).stream()
                .collect(Collectors.toMap(TeamMember::teamId, TeamMember::role));
        Map<Long, String> sportNames = sportService.listSports().stream()
                .collect(Collectors.toMap(Sport::id, Sport::name));
        return teamRepository.findAllByIds(roles.keySet()).stream()
                .sorted(Comparator.comparing(Team::isArchived)
                        .thenComparing(Team::name, String.CASE_INSENSITIVE_ORDER))
                .map(team -> new MyTeamResponse(
                        team.id(),
                        team.name(),
                        team.sportId(),
                        sportNames.get(team.sportId()),
                        team.isArchived(),
                        roles.get(team.id())
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> getMembers(long teamId) {
        teamGuard.getTeam(teamId);
        List<TeamMember> members = memberRepository.findByTeamId(teamId);
        Map<Long, String> usernames = userApi.findUsernames(members.stream().map(TeamMember::userId).toList());
        return members.stream()
                .map(member -> new MemberResponse(
                        member.userId(),
                        usernames.get(member.userId()),
                        member.role(),
                        member.joinedAt()
                ))
                .toList();
    }

    @Transactional
    public TeamResponse updateTeam(long userId, long teamId, String name, String description) {
        Team team = teamGuard.lockTeam(teamId);
        teamGuard.requireCaptain(teamId, userId);
        teamGuard.requireNotArchived(team);
        if (teamRepository.existsByNameForOtherTeam(team.sportId(), name, teamId)) {
            throw new DuplicateResourceException("A team with this name already exists in this sport");
        }
        teamRepository.update(teamId, name, description);
        return getTeam(teamId);
    }

    @Transactional
    public TeamResponse archiveTeam(long userId, long teamId) {
        Team team = teamGuard.lockTeam(teamId);
        teamGuard.requireCaptain(teamId, userId);
        if (team.isArchived()) {
            throw new InvalidStateException("The team is already archived");
        }
        if (participationPolicy.isInActiveTournament(teamId)) {
            throw new InvalidStateException("A team cannot be archived while it plays in an active tournament");
        }
        if (participationPolicy.hasOpenRegistration(teamId)) {
            throw new InvalidStateException("Withdraw the team from its open tournaments before archiving it");
        }
        invitationRepository.rejectAllPending(teamId);
        teamRepository.archive(teamId);
        return getTeam(teamId);
    }

    @Transactional
    public void deleteTeam(long userId, long teamId) {
        teamGuard.lockTeam(teamId);
        teamGuard.requireCaptain(teamId, userId);
        if (participationPolicy.hasRegistrationHistory(teamId)) {
            throw new InvalidStateException("A team with tournament history can only be archived");
        }
        teamRepository.delete(teamId);
    }
}
