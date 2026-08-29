package org.wolvitor.MuSync.scheduler;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.wolvitor.MuSync.services.MusicSyncService;

@Service
@RequiredArgsConstructor
public class MusicSyncScheduler {

    private final MusicSyncService musicSyncService;

    @Scheduled(fixedDelay = 600000, initialDelay = 600000) // every 10 minutes
    public void periodicSync() {
        musicSyncService.syncMusicDirectory();
        musicSyncService.syncAmbienceDirectory();
        musicSyncService.syncSoundboardDirectory();
    }
}
