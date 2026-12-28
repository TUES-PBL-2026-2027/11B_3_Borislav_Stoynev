package com.brackethub.statistics.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.brackethub.statistics.dto.response.StandingResponse;
import com.brackethub.tournament.api.MatchSnapshot;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StandingsCalculatorTest {

    private static final long TOURNAMENT = 10;
    private static final long WOLVES = 1;
    private static final long BEARS = 2;
    private static final long FOXES = 3;
    private static final long ANTS = 4;

    private final StandingsCalculator calculator = new StandingsCalculator();

    @Test
    void givesThreePointsForWinAndOneForDraw() {
        List<StandingResponse> standings = calculator.calculate(
                Map.of(WOLVES, "Wolves", BEARS, "Bears", FOXES, "Foxes"),
                List.of(played(WOLVES, 3, 1, BEARS), played(FOXES, 2, 2, WOLVES), pending(BEARS, FOXES)));

        assertThat(standings).containsExactly(
                new StandingResponse(1, WOLVES, "Wolves", 2, 1, 1, 0, 5, 3, 2, 4),
                new StandingResponse(2, FOXES, "Foxes", 1, 0, 1, 0, 2, 2, 0, 1),
                new StandingResponse(3, BEARS, "Bears", 1, 0, 0, 1, 1, 3, -2, 0));
    }

    @Test
    void ranksTeamsWithEqualPointsByDifference() {
        assertRanks(List.of(played(WOLVES, 5, 0, BEARS), played(FOXES, 1, 0, ANTS)),
                "1 Wolves", "2 Foxes", "3 Ants", "4 Bears");
    }

    @Test
    void ranksTeamsWithEqualPointsAndDifferenceByTheirOwnMatch() {
        assertRanks(List.of(
                        played(WOLVES, 1, 0, BEARS), played(WOLVES, 0, 2, FOXES), played(WOLVES, 2, 0, ANTS),
                        played(BEARS, 1, 0, FOXES), played(BEARS, 1, 0, ANTS), played(FOXES, 0, 3, ANTS)),
                "1 Wolves", "2 Bears", "3 Ants", "4 Foxes");
    }

    @Test
    void sharesRankUntilAllMatchesBetweenTiedTeamsArePlayed() {
        assertRanks(List.of(
                        played(WOLVES, 1, 0, BEARS), played(BEARS, 2, 0, ANTS), played(FOXES, 1, 0, ANTS),
                        pending(WOLVES, FOXES), pending(BEARS, FOXES), pending(WOLVES, ANTS)),
                "1 Bears", "1 Foxes", "1 Wolves", "4 Ants");
    }

    @Test
    void sharesRankWhenTiedTeamsBeatEachOtherInCircle() {
        assertRanks(List.of(
                        played(WOLVES, 1, 0, BEARS), played(BEARS, 1, 0, FOXES), played(FOXES, 1, 0, WOLVES),
                        played(WOLVES, 0, 0, ANTS), played(BEARS, 0, 0, ANTS), played(FOXES, 0, 0, ANTS)),
                "1 Bears", "1 Foxes", "1 Wolves", "4 Ants");
    }

    @Test
    void includesTeamsWithoutPlayedMatches() {
        assertRanks(List.of(), "1 Ants", "1 Bears", "1 Foxes", "1 Wolves");
    }

    private void assertRanks(List<MatchSnapshot> matches, String... expected) {
        Map<Long, String> teamNames = Map.of(WOLVES, "Wolves", BEARS, "Bears", FOXES, "Foxes", ANTS, "Ants");
        assertThat(calculator.calculate(teamNames, matches))
                .extracting(standing -> standing.rank() + " " + standing.teamName())
                .containsExactly(expected);
    }

    private static MatchSnapshot played(long teamAId, int scoreA, int scoreB, long teamBId) {
        return new MatchSnapshot(TOURNAMENT, teamAId, teamBId, scoreA, scoreB, true);
    }

    private static MatchSnapshot pending(long teamAId, long teamBId) {
        return new MatchSnapshot(TOURNAMENT, teamAId, teamBId, null, null, false);
    }
}
