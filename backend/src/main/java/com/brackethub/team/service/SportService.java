package com.brackethub.team.service;

import com.brackethub.exception.custom.DuplicateResourceException;
import com.brackethub.exception.custom.InvalidStateException;
import com.brackethub.exception.custom.ResourceNotFoundException;
import com.brackethub.team.entity.Sport;
import com.brackethub.team.repository.SportRepository;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SportService {

    private final SportRepository sportRepository;

    public SportService(SportRepository sportRepository) {
        this.sportRepository = sportRepository;
    }

    @Transactional(readOnly = true)
    public List<Sport> listSports() {
        return sportRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Sport getSport(long sportId) {
        return sportRepository.findById(sportId)
                .orElseThrow(() -> new ResourceNotFoundException("Sport not found"));
    }

    @Transactional
    public Sport createSport(String name) {
        if (sportRepository.existsByName(name)) {
            throw new DuplicateResourceException("A sport with this name already exists");
        }
        long sportId = sportRepository.insert(name);
        return getSport(sportId);
    }

    @Transactional
    public Sport renameSport(long sportId, String name) {
        getSport(sportId);
        if (sportRepository.existsByNameForOtherSport(name, sportId)) {
            throw new DuplicateResourceException("A sport with this name already exists");
        }
        sportRepository.updateName(sportId, name);
        return getSport(sportId);
    }

    @Transactional
    public void deleteSport(long sportId) {
        getSport(sportId);
        try {
            sportRepository.delete(sportId);
        } catch (DataIntegrityViolationException ex) {
            throw new InvalidStateException("A sport that is used by teams or tournaments cannot be deleted");
        }
    }
}
