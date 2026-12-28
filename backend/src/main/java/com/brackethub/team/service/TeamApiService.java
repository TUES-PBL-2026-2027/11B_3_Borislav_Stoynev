package com.brackethub.team.service;

import com.brackethub.team.api.TeamApi;
import com.brackethub.team.api.TeamSnapshot;
import com.brackethub.team.entity.Sport;
import com.brackethub.team.entity.Team;
import com.brackethub.team.entity.TeamMember;
import com.brackethub.team.repository.SportRepository;
import com.brackethub.team.repository.TeamMemberRepository;
import com.brackethub.team.repository.TeamRepository;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeamApiService implements TeamApi {

    private final SportRepository sportRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository memberRepository;
    private final TeamGuard teamGuard;

    public TeamApiService(SportRepository sportRepository,
        TeamRepository teamRepository,
        TeamMemberRepository memberRepository,
        TeamGuard teamGuard) {
        this.sportRepository = sportRepository;
        this.teamRepository = teamRepository;
        this.memberRepository = memberRepository;
        this.teamGuard = teamGuard;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsSport(long sportId) {
        return sportRepository.findById(sportId).isPresent();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, String> findSportNames() {
        return sportRepository.findAll().stream()
                .collect(Collectors.toMap(Sport::id, Sport::name));
    }

    @Override
    @Transactional(readOnly = true)
    public TeamSnapshot getTeam(long teamId) {
        Team team = teamGuard.getTeam(teamId);
        return toSnapshot(team, memberRepository.findByTeamId(teamId));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public TeamSnapshot lockTeam(long teamId) {
        Team team = teamGuard.lockTeam(teamId);
        return toSnapshot(team, memberRepository.findByTeamId(teamId));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public List<TeamSnapshot> lockTeams(Collection<Long> teamIds) {
        return toSnapshots(teamRepository.lockAllByIds(teamIds));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TeamSnapshot> getTeams(Collection<Long> teamIds) {
        return toSnapshots(teamRepository.findAllByIds(teamIds));
    }

    private List<TeamSnapshot> toSnapshots(List<Team> teams) {
        List<Long> teamIds = teams.stream().map(Team::id).toList();
        Map<Long, List<TeamMember>> members = memberRepository.findByTeamIds(teamIds).stream()
                .collect(Collectors.groupingBy(TeamMember::teamId));
        return teams.stream()
                .map(team -> toSnapshot(team, members.get(team.id())))
                .toList();
    }

    private TeamSnapshot toSnapshot(Team team, List<TeamMember> members) {
        long captainId = members.stream()
                .filter(TeamMember::isCaptain)
                .map(TeamMember::userId)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Team " + team.id() + " has no captain"));
        return new TeamSnapshot(
                team.id(),
                team.sportId(),
                team.name(),
                team.isArchived(),
                captainId,
                members.stream().map(TeamMember::userId).toList()
        );
    }
}
