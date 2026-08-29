package org.wolvitor.MuSync.startup;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.wolvitor.MuSync.services.MusicSyncService;

@Component
@RequiredArgsConstructor
public class MusicSyncStartup {

    private final MusicSyncService musicSyncService;

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        musicSyncService.syncMusicDirectory();
        musicSyncService.syncAmbienceDirectory();
        musicSyncService.syncSoundboardDirectory();
    }
}