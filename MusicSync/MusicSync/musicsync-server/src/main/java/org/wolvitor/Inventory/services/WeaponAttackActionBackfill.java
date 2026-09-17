package org.wolvitor.Inventory.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.enums.ItemCategory;

import java.util.List;

// Creates the generated attack Action for weapon items that don't have one
// yet -- the weapons seeded by Flyway (V8) and any weapon created before
// MUSYNC-230. Runs on every start and does nothing once all weapons have
// their Action. Uses WeaponAttackActionSync, so the mapping lives in one place.
@Component
@RequiredArgsConstructor
@Slf4j
public class WeaponAttackActionBackfill implements ApplicationRunner {

    private final CatalogItemRepository catalogItemRepository;
    private final WeaponAttackActionSync weaponAttackActionSync;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<CatalogItem> weapons = catalogItemRepository.findByCategoryWithoutWeaponAttack(ItemCategory.WEAPON);
        for (CatalogItem weapon : weapons) {
            weaponAttackActionSync.sync(weapon);
            catalogItemRepository.save(weapon);
        }
        if (!weapons.isEmpty()) {
            log.info("Created the attack action for {} weapon item(s).", weapons.size());
        }
    }
}
