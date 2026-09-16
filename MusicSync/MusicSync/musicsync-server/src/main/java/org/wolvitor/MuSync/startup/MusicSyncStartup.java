package org.wolvitor.MuSync.startup;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.wolvitor.MuSync.services.MusicSyncService;

// On by default. Set musicsync.startup-sync.enabled=false (env var
// MUSICSYNC_STARTUPSYNC_ENABLED=false) when running against a database whose
// tracks don't match the local audio folders, e.g. a Neon branch of prod --
// otherwise the sync treats every prod track as missing and deletes it.
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "musicsync.startup-sync.enabled", havingValue = "true", matchIfMissing = true)
public class MusicSyncStartup {

    private final MusicSyncService musicSyncService;

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        musicSyncService.syncMusicDirectory();
        musicSyncService.syncAmbienceDirectory();
        musicSyncService.syncSoundboardDirectory();
    }
}
