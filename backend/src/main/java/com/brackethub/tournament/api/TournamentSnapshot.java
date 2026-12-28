package com.brackethub.tournament.api;

public record TournamentSnapshot(
        long id,
        String name,
        TournamentFormat format,
        TournamentStatus status
) {
}
