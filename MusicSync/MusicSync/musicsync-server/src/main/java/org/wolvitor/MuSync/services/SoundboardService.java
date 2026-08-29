package org.wolvitor.MuSync.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.wolvitor.MuSync.entities.SoundboardTrack;
import org.wolvitor.MuSync.repos.SoundboardTrackRepository;

@Service
@RequiredArgsConstructor
public class SoundboardService {

    @Autowired
    private SoundboardTrackRepository repository;

    public SoundboardTrack findById(Long songId) {
        return repository.findById(songId).orElse(null);
    }
}
