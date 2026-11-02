package org.wolvitor.Classes.startup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

// Applies musicsync-server/src/main/resources/seed/srd-backgrounds.json on
// every boot -- see SrdBackgroundSeedApplier for the upsert contract. Runs
// after feats (SrdFeatSeeder, 7).
//
// Deliberately NOT @Transactional: the transactional work lives on the
// applier bean, so a failure rolls back every write it made while this
// catch lets the application finish starting (seeding spec D12).
@Component
@RequiredArgsConstructor
@Slf4j
public class SrdBackgroundSeeder {

    private final SrdBackgroundSeedApplier applier;

    @Order(8)
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        try {
            applier.apply();
        } catch (Exception e) {
            log.error("SRD background seed failed to apply; the transaction was rolled back and the application "
                    + "is continuing to start.", e);
        }
    }
}
