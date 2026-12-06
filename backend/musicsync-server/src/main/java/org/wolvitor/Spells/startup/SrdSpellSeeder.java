package org.wolvitor.Spells.startup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

// Applies musicsync-server/src/main/resources/seed/srd-spells.json against
// the global (campaignId == null) spell catalogue on every boot -- see
// SrdSpellSeedApplier for the upsert contract itself. Runs after
// GlobalClassSeeder (0), ClassSpellBudgetSeeder (1) and
// SubclassSelectionSeeder (2); later content seeders order after this one
// (umbrella spec D15).
//
// Deliberately NOT @Transactional here: the transactional work lives on
// SrdSpellSeedApplier, a separate collaborator bean, because a
// self-invoked @Transactional method (this class calling its own
// annotated method) bypasses the Spring AOP proxy and the transaction --
// and its rollback -- would never actually apply. Catching at THIS layer,
// outside the transaction, is what lets a bad seed roll back every write
// it made while still letting the application finish starting (Global
// Constraints: "one transaction; on any error rolls back, logs at ERROR,
// and the app still starts").
@Component
@RequiredArgsConstructor
@Slf4j
public class SrdSpellSeeder {

    private final SrdSpellSeedApplier applier;

    @Order(3)
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        try {
            applier.apply();
        } catch (Exception e) {
            log.error("SRD spell seed failed to apply; the transaction was rolled back and the application is "
                    + "continuing to start.", e);
        }
    }
}
