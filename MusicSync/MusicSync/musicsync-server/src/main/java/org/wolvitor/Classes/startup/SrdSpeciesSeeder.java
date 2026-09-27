package org.wolvitor.Classes.startup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

// Applies musicsync-server/src/main/resources/seed/srd-species.json on every
// boot -- see SrdSpeciesSeedApplier for the upsert contract. Runtime order is
// umbrella spec D15: spells (SrdSpellSeeder, 3) -> class features (4) ->
// subclasses (5) -> species (6, this one) -> feats (7, SrdFeatSeeder); 4 and 5 are reserved for the
// E6 and E5 seeders. Skills (SkillDefinitionSeeder, -1) come first.
//
// Deliberately NOT @Transactional: the transactional work lives on the
// applier bean, so a failure rolls back every write it made while this
// catch lets the application finish starting (seeding spec D12).
@Component
@RequiredArgsConstructor
@Slf4j
public class SrdSpeciesSeeder {

    private final SrdSpeciesSeedApplier applier;

    @Order(6)
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        try {
            applier.apply();
        } catch (Exception e) {
            log.error("SRD species seed failed to apply; the transaction was rolled back and the application is "
                    + "continuing to start.", e);
        }
    }
}
