package org.wolvitor.MuSync.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.wolvitor.MuSync.entities.AmbienceTrack;
import org.wolvitor.MuSync.repos.AmbienceTrackRepository;

@Service
@RequiredArgsConstructor
public class AmbienceService {

    @Autowired
    private AmbienceTrackRepository repository;

    public AmbienceTrack findById(Long songId) {
        return repository.findById(songId).orElse(null);
    }
}
