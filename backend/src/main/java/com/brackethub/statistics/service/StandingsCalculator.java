package com.brackethub.statistics.service;

import com.brackethub.statistics.dto.response.StandingResponse;
import com.brackethub.tournament.api.MatchSnapshot;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class StandingsCalculator {

    public List<StandingResponse> calculate(Map<Long, String> teamNames, List<MatchSnapshot> matches) {
        Collection<TeamTally> tallies = tally(teamNames.keySet(), matches).values();
        Map<Long, Integer> headToHeadPoints = findHeadToHeadPoints(tallies, matches);
        Comparator<TeamTally> bestFirst = Comparator.comparingInt(TeamTally::points)
                .thenComparingInt(TeamTally::difference)
                .thenComparingInt(tally -> headToHeadPoints.get(tally.teamId()))
                .reversed();
        List<TeamTally> ordered = tallies.stream()
                .sorted(bestFirst.thenComparing(
                        tally -> teamNames.get(tally.teamId()), String.CASE_INSENSITIVE_ORDER))
                .toList();

        List<StandingResponse> standings = new ArrayList<>();
        int rank = 1;
        for (int i = 0; i < ordered.size(); i++) {
            TeamTally tally = ordered.get(i);
            if (i > 0 && bestFirst.compare(ordered.get(i - 1), tally) != 0) {
                rank = i + 1;
            }
            standings.add(toStanding(rank, teamNames.get(tally.teamId()), tally));
        }
        return standings;
    }

    private Map<Long, TeamTally> tally(Set<Long> teamIds, List<MatchSnapshot> matches) {
        Map<Long, TeamTally> tallies = new HashMap<>();
        teamIds.forEach(teamId -> tallies.put(teamId, new TeamTally(teamId)));
        matches.stream()
                .filter(MatchSnapshot::completed)
                .forEach(match -> {
                    tallies.get(match.teamAId()).addMatch(match.scoreA(), match.scoreB());
                    tallies.get(match.teamBId()).addMatch(match.scoreB(), match.scoreA());
                });
        return tallies;
    }

    private Map<Long, Integer> findHeadToHeadPoints(Collection<TeamTally> tallies, List<MatchSnapshot> matches) {
        Map<List<Integer>, Set<Long>> tiedTeams = tallies.stream()
                .collect(Collectors.groupingBy(
                        tally -> List.of(tally.points(), tally.difference()),
                        Collectors.mapping(TeamTally::teamId, Collectors.toSet())));
        Map<Long, Integer> points = new HashMap<>();
        for (Set<Long> teamIds : tiedTeams.values()) {
            List<MatchSnapshot> mutualMatches = matches.stream()
                    .filter(match -> teamIds.contains(match.teamAId()) && teamIds.contains(match.teamBId()))
                    .toList();
            boolean allCompleted = mutualMatches.stream().allMatch(MatchSnapshot::completed);
            tally(teamIds, mutualMatches).values()
                    .forEach(tally -> points.put(tally.teamId(), allCompleted ? tally.points() : 0));
        }
        return points;
    }

    private StandingResponse toStanding(int rank, String teamName, TeamTally tally) {
        return new StandingResponse(
                rank,
                tally.teamId(),
                teamName,
                tally.played(),
                tally.wins(),
                tally.draws(),
                tally.losses(),
                tally.scored(),
                tally.conceded(),
                tally.difference(),
                tally.points()
        );
    }
}
