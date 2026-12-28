package com.brackethub.tournament.format;

import static org.assertj.core.api.Assertions.assertThat;

import com.brackethub.tournament.entity.MatchStatus;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RoundRobinStrategyTest {

    private final RoundRobinStrategy strategy = new RoundRobinStrategy();

    @ParameterizedTest
    @ValueSource(ints = {3, 4, 5, 6, 7, 8})
    void everyPairPlaysExactlyOnce(int teamCount) {
        List<MatchPlan> plans = strategy.generateMatches(teamIds(teamCount));

        assertThat(plans).hasSize(teamCount * (teamCount - 1) / 2);
        assertThat(plans)
                .extracting(plan -> Set.of(plan.teamAId(), plan.teamBId()))
                .doesNotHaveDuplicates();
        assertThat(plans).allMatch(plan -> plan.initialStatus() == MatchStatus.READY && plan.nextPosition() == null);
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 4, 5, 6, 7, 8})
    void noTeamPlaysTwiceInOneRound(int teamCount) {
        List<MatchPlan> plans = strategy.generateMatches(teamIds(teamCount));

        Map<Integer, List<MatchPlan>> rounds = plans.stream()
                .collect(Collectors.groupingBy(plan -> plan.position().roundNumber()));
        assertThat(rounds).hasSize(teamCount % 2 == 0 ? teamCount - 1 : teamCount);
        assertThat(rounds.values()).allSatisfy(round -> {
            assertThat(round).hasSize(teamCount / 2);
            assertThat(round.stream().flatMap(plan -> Stream.of(plan.teamAId(), plan.teamBId())))
                    .doesNotHaveDuplicates();
        });
    }

    private static List<Long> teamIds(int teamCount) {
        return LongStream.rangeClosed(1, teamCount).boxed().toList();
    }
}
