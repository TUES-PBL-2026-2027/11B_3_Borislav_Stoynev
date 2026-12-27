package com.brackethub.team.api;

public interface TeamParticipationPolicy {

    boolean isInActiveTournament(long teamId);

    boolean hasOpenRegistration(long teamId);

    boolean hasRegistrationHistory(long teamId);
}
