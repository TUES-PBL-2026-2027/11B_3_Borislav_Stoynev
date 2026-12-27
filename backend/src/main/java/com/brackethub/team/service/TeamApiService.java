package com.brackethub.team.service;

import com.brackethub.team.api.TeamApi;
import com.brackethub.team.entity.Sport;
import com.brackethub.team.repository.SportRepository;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeamApiService implements TeamApi {

    private final SportRepository sportRepository;

    public TeamApiService(SportRepository sportRepository) {
        this.sportRepository = sportRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsSport(long sportId) {
        return sportRepository.findById(sportId).isPresent();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, String> findSportNames() {
        return sportRepository.findAll().stream()
                .collect(Collectors.toMap(Sport::id, Sport::name));
    }
}
