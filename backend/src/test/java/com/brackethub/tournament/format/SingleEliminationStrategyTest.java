package com.brackethub.tournament.format;

import static org.assertj.core.api.Assertions.assertThat;

import com.brackethub.tournament.entity.MatchStatus;
import java.util.List;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class SingleEliminationStrategyTest {

    private final SingleEliminationStrategy strategy = new SingleEliminationStrategy();

    @ParameterizedTest
    @CsvSource({"4, 2", "8, 3", "16, 4"})
    void createsOneMatchLessThanTeams(int teamCount, int roundCount) {
        List<MatchPlan> plans = strategy.generateMatches(teamIds(teamCount));

        assertThat(plans).hasSize(teamCount - 1);
        assertThat(plans).extracting(MatchPlan::position).doesNotHaveDuplicates();
        assertThat(plans.getLast().position()).isEqualTo(new MatchPosition(roundCount, 1));
    }

    @ParameterizedTest
    @ValueSource(ints = {4, 8, 16})
    void everyTeamPlaysOnceInFirstRound(int teamCount) {
        List<MatchPlan> plans = strategy.generateMatches(teamIds(teamCount));

        List<MatchPlan> firstRound = plans.stream()
                .filter(plan -> plan.position().roundNumber() == 1)
                .toList();
        assertThat(firstRound).allMatch(plan -> plan.initialStatus() == MatchStatus.READY);
        assertThat(firstRound.stream().flatMap(plan -> Stream.of(plan.teamAId(), plan.teamBId())))
                .containsExactlyInAnyOrderElementsOf(teamIds(teamCount));
        assertThat(plans.stream().filter(plan -> plan.position().roundNumber() > 1))
                .allMatch(plan -> plan.initialStatus() == MatchStatus.PENDING);
    }

    @ParameterizedTest
    @ValueSource(ints = {4, 8, 16})
    void winnersFillEverySlotOfTheNextRounds(int teamCount) {
        List<MatchPlan> plans = strategy.generateMatches(teamIds(teamCount));

        List<String> filledSlots = plans.stream()
                .filter(plan -> plan.nextPosition() != null)
                .map(plan -> plan.nextPosition() + " " + plan.nextSlot())
                .toList();
        List<String> emptySlots = plans.stream()
                .filter(plan -> plan.position().roundNumber() > 1)
                .flatMap(plan -> Stream.of(plan.position() + " A", plan.position() + " B"))
                .toList();
        assertThat(filledSlots).containsExactlyInAnyOrderElementsOf(emptySlots);
    }

    private static List<Long> teamIds(int teamCount) {
        return LongStream.rangeClosed(1, teamCount).boxed().toList();
    }
}
