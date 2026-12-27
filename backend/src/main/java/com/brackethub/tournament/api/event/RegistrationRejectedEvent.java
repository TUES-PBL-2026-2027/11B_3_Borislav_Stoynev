package com.brackethub.tournament.api.event;

public record RegistrationRejectedEvent(
        long tournamentId,
        String tournamentName,
        String teamName,
        long captainId
) {
}
