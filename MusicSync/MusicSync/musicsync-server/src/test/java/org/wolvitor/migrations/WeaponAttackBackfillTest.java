package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Inventory.services.WeaponAttackActionBackfill;
import org.wolvitor.Inventory.services.WeaponAttackActionSync;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.ItemCategory;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

// The seeded global weapons (V8) get their attack Action from the backfill.
// The backfill itself isn't imported as a bean: as an ApplicationRunner,
// Spring Boot would run it at context startup, outside this test's
// transaction, permanently committing rows into the shared container. It is
// built by hand instead, so both run() calls happen inside the test's own
// (rolled-back) transaction.
@Import(WeaponAttackActionSync.class)
class WeaponAttackBackfillTest extends PostgresMigrationTestBase {

    private static final long NO_CAMPAIGN = -1L;

    @Autowired
    private WeaponAttackActionSync weaponAttackActionSync;
    @Autowired
    private CatalogItemRepository catalogItemRepository;
    @Autowired
    private TestEntityManager entityManager;

    private Map<String, Action> attacksByWeaponName() {
        entityManager.flush();
        entityManager.clear();
        List<CatalogItem> weapons = catalogItemRepository.findVisibleToCampaign(NO_CAMPAIGN, ItemCategory.WEAPON, null);
        assertThat(weapons).hasSize(37).allSatisfy(weapon ->
                assertThat(weapon.getActions()).filteredOn(Action::isWeaponAttack).hasSize(1));
        return weapons.stream().collect(Collectors.toMap(CatalogItem::getName,
                weapon -> weapon.getActions().stream().filter(Action::isWeaponAttack).findFirst().orElseThrow(),
                (a, b) -> a));
    }

    @Test
    void everySeededWeaponGetsExactlyOneAttackEvenWhenRunTwice() {
        WeaponAttackActionBackfill backfill = new WeaponAttackActionBackfill(catalogItemRepository, weaponAttackActionSync);
        backfill.run(null);
        backfill.run(null);

        Map<String, Action> attacks = attacksByWeaponName();

        Action longsword = attacks.get("Longsword");
        assertThat(longsword.getMainAbility()).isEqualTo(Ability.STR);
        assertThat(longsword.getRange()).isEqualTo(5);
        assertThat(longsword.getAttackModifier()).isZero();
        assertThat(longsword.getDamages()).singleElement().satisfies(damage -> {
            assertThat(damage.getDie()).isEqualTo(DamageDie.D8);
            assertThat(damage.getDamageType()).isEqualTo(DamageTypes.SLASHING);
        });
        assertThat(attacks.get("Glaive").getRange()).isEqualTo(10);
        assertThat(attacks.get("Longbow").getRange()).isEqualTo(150);
        // Thrown melee weapons attack in melee; ranged weapons use their normal range.
        for (String thrownMelee : List.of("Dagger", "Handaxe", "Javelin", "Light Hammer", "Spear", "Trident")) {
            assertThat(attacks.get(thrownMelee).getRange()).as(thrownMelee).isEqualTo(5);
        }
        assertThat(attacks.get("Dart").getRange()).isEqualTo(20);
        assertThat(attacks.get("Net").getRange()).isEqualTo(5);
        assertThat(attacks.get("Longbow").getMainAbility()).isEqualTo(Ability.DEX);
        assertThat(attacks.get("Net").getDamages()).isEmpty();
        assertThat(attacks.get("Blowgun").getDamages()).extracting(Damage::getBaseDamage).containsExactly(1);
        assertThat(catalogItemRepository.findByCategoryWithoutWeaponAttack(ItemCategory.WEAPON)).isEmpty();
    }
}
