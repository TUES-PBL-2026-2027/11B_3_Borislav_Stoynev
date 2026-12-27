package com.brackethub.tournament.api.event;

public record RegistrationApprovedEvent(
        long tournamentId,
        String tournamentName,
        String teamName,
        long captainId
) {
}
