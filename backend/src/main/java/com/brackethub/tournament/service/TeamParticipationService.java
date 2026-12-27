package com.brackethub.tournament.service;

import com.brackethub.team.api.TeamParticipationPolicy;
import com.brackethub.tournament.api.TournamentStatus;
import com.brackethub.tournament.repository.RegistrationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeamParticipationService implements TeamParticipationPolicy {

    private final RegistrationRepository registrationRepository;

    public TeamParticipationService(RegistrationRepository registrationRepository) {
        this.registrationRepository = registrationRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isInActiveTournament(long teamId) {
        return registrationRepository.existsActiveByTeamId(teamId, TournamentStatus.IN_PROGRESS);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasOpenRegistration(long teamId) {
        return registrationRepository.existsActiveByTeamId(teamId, TournamentStatus.REGISTRATION_OPEN);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasRegistrationHistory(long teamId) {
        return registrationRepository.existsByTeamId(teamId);
    }
}
