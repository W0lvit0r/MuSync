package org.wolvitor.Classes.startup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

// Applies musicsync-server/src/main/resources/seed/srd-class-features.json on
// every boot -- see SrdClassFeatureSeedApplier for the upsert contract.
// Runtime order is umbrella spec D15: skills (-1) -> global classes (0) ->
// spell budgets (1) -> Subclass Selections (2) -> spells (3) -> class
// features (4, this one) -> subclasses (5) -> species (6) -> feats (7).
//
// Deliberately NOT @Transactional: the transactional work lives on the
// applier bean, so a failure rolls back every write it made while this
// catch lets the application finish starting (seeding spec D12).
@Component
@RequiredArgsConstructor
@Slf4j
public class SrdClassFeatureSeeder {

    private final SrdClassFeatureSeedApplier applier;

    @Order(4)
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        try {
            applier.apply();
        } catch (Exception e) {
            log.error("SRD class feature seed failed to apply; the transaction was rolled back and the application "
                    + "is continuing to start.", e);
        }
    }
}
