package com.brackethub.tournament.format;

import com.brackethub.tournament.api.TournamentFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class TournamentFormats {

    private final Map<TournamentFormat, TournamentFormatStrategy> strategies;

    public TournamentFormats(List<TournamentFormatStrategy> strategies) {
        this.strategies = strategies.stream()
                .collect(Collectors.toMap(TournamentFormatStrategy::format, strategy -> strategy));
    }

    public TournamentFormatStrategy of(TournamentFormat format) {
        TournamentFormatStrategy strategy = strategies.get(format);
        if (strategy == null) {
            throw new IllegalStateException("No strategy for format " + format);
        }
        return strategy;
    }
}
