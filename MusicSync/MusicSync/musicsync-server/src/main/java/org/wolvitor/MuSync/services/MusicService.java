package org.wolvitor.MuSync.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.wolvitor.MuSync.entities.MusicFile;
import org.wolvitor.MuSync.repos.MusicFileRepository;

@Service
@RequiredArgsConstructor
public class MusicService {

    @Autowired
    private MusicFileRepository repository;

    public MusicFile findById(Long songId) {
        return repository.findById(songId).orElse(null);
    }
}
