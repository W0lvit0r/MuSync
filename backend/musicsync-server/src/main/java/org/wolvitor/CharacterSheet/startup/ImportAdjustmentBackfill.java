package org.wolvitor.CharacterSheet.startup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

// A6: runs after every content seeder (orders 0-7), because the derived
// values it compares against need the V36 catalogue data (class saves,
// grants, HP passives). Deliberately not @Transactional -- see SrdSpeciesSeeder.
@Component
@RequiredArgsConstructor
@Slf4j
public class ImportAdjustmentBackfill {

    private final ImportAdjustmentBackfillApplier applier;

    @Order(20)
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        try {
            applier.apply();
        } catch (Exception e) {
            log.error("Import-adjustment backfill failed; rolled back, will retry next boot.", e);
        }
    }
}
