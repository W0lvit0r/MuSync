package org.wolvitor.MuSync.scheduler;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.wolvitor.MuSync.services.MusicSyncService;

@Service
@RequiredArgsConstructor
public class MusicSyncScheduler {

    private final MusicSyncService musicSyncService;

    // Once a day instead of every 10 minutes: local files change rarely, and
    // hitting the DB on a fixed short delay never lets the Neon compute
    // endpoint autosuspend, which is pure CU-hrs burned for no reason.
    @Scheduled(cron = "0 0 4 * * *") // 4am server time
    public void periodicSync() {
        musicSyncService.syncMusicDirectory();
        musicSyncService.syncAmbienceDirectory();
        musicSyncService.syncSoundboardDirectory();
    }
}
