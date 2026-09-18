package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.wolvitor.Inventory.entities.BaseArmor;
import org.wolvitor.Inventory.entities.BaseWeapon;
import org.wolvitor.Inventory.entities.ItemArmorStats;
import org.wolvitor.Inventory.entities.ItemWeaponStats;
import org.wolvitor.Inventory.entities.WeaponDamage;
import org.wolvitor.Inventory.repos.BaseArmorRepository;
import org.wolvitor.Inventory.repos.BaseWeaponRepository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.Rarity;
import org.wolvitor.enums.WeaponType;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// V8 (MUSYNC-217): one global catalog item per base armor/weapon, named like
// D&D Beyond, with every value copied from the base.
class MundaneWeaponAndArmorSeedTest extends PostgresMigrationTestBase {

    // No campaign has this id, so only global items are returned.
    private static final long NO_CAMPAIGN = -1L;

    @Autowired
    private CatalogItemRepository catalogItemRepository;

    @Autowired
    private BaseArmorRepository baseArmorRepository;

    @Autowired
    private BaseWeaponRepository baseWeaponRepository;

    @Test
    void everyBaseArmorHasExactlyOneMatchingGlobalItem() {
        List<CatalogItem> armorItems = catalogItemRepository.findVisibleToCampaign(NO_CAMPAIGN, ItemCategory.ARMOR, null);
        assertThat(armorItems).hasSize(12);

        for (BaseArmor base : baseArmorRepository.findAll()) {
            List<CatalogItem> matches = armorItems.stream()
                    .filter(item -> item.getArmorStats().getBaseArmor().getId().equals(base.getId()))
                    .toList();
            assertThat(matches).as(base.getArmorType().name()).hasSize(1);
            CatalogItem item = matches.get(0);
            ItemArmorStats stats = item.getArmorStats();
            assertThat(item.getName()).isEqualTo(base.getArmorType().getDisplayName());
            assertThat(item.getCampaignId()).isNull();
            assertThat(item.getItemType()).isNull();
            assertThat(item.getRarity()).isEqualTo(Rarity.COMMON);
            assertThat(item.isAttunable()).isFalse();
            assertThat(item.getWeight()).isEqualTo(base.getWeight());
            assertThat(item.getValue()).isEqualByComparingTo(base.getValue());
            assertThat(stats.getBaseAc()).isEqualTo(base.getBaseAc());
            assertThat(stats.getAbility()).isEqualTo(base.getAbility());
            assertThat(stats.getMaxAbilityBonus()).isEqualTo(base.getMaxAbilityBonus());
            assertThat(stats.getFlatBonus()).isEqualTo(base.getFlatBonus());
            assertThat(stats.getStrRequirement()).isEqualTo(base.getStrRequirement());
            assertThat(stats.isStealthDisadvantage()).isEqualTo(base.isStealthDisadvantage());
        }
    }

    @Test
    void everyBaseWeaponHasExactlyOneMatchingGlobalItem() {
        List<CatalogItem> weaponItems = catalogItemRepository.findVisibleToCampaign(NO_CAMPAIGN, ItemCategory.WEAPON, null);
        assertThat(weaponItems).hasSize(37);

        for (BaseWeapon base : baseWeaponRepository.findAll()) {
            List<CatalogItem> matches = weaponItems.stream()
                    .filter(item -> item.getWeaponStats().getBaseWeapon().getId().equals(base.getId()))
                    .toList();
            assertThat(matches).as(base.getWeaponType().name()).hasSize(1);
            CatalogItem item = matches.get(0);
            ItemWeaponStats stats = item.getWeaponStats();
            assertThat(item.getName()).isEqualTo(base.getWeaponType().getDisplayName());
            assertThat(item.getCampaignId()).isNull();
            assertThat(item.getRarity()).isEqualTo(Rarity.COMMON);
            assertThat(item.isAttunable()).isFalse();
            assertThat(item.getWeight()).isEqualTo(base.getWeight());
            assertThat(item.getValue()).isEqualByComparingTo(base.getValue());
            assertThat(stats.getAttackAbility()).isEqualTo(base.isRanged() ? Ability.DEX : Ability.STR);
            assertThat(stats.getAttackModifier()).isZero();
            assertThat(stats.getProperties()).containsExactlyInAnyOrderElementsOf(base.getProperties());
            assertThat(stats.getNormalRange()).isEqualTo(base.getNormalRange());
            assertThat(stats.getLongRange()).isEqualTo(base.getLongRange());
            assertThat(stats.getVersatileDie()).isEqualTo(base.getVersatileDie());
            assertThat(stats.getVersatileAmount()).isEqualTo(base.getVersatileAmount());
            assertThat(stats.getMastery()).isEqualTo(base.getMastery());
            if (base.getDamageType() == null) {
                assertThat(stats.getDamages()).isEmpty();
            } else {
                assertThat(stats.getDamages()).singleElement().satisfies(damage -> {
                    assertThat(damage.getDie()).isEqualTo(base.getDamageDie());
                    assertThat(damage.getAmount()).isEqualTo(base.getDamageAmount());
                    assertThat(damage.getBaseDamage()).isEqualTo(base.getDamageFlat());
                    assertThat(damage.getDamageType()).isEqualTo(base.getDamageType());
                });
            }
        }
    }

    @Test
    void namesMatchWhatDndBeyondExports() {
        List<String> names = catalogItemRepository.findVisibleToCampaign(NO_CAMPAIGN, null, null).stream()
                .map(CatalogItem::getName)
                .toList();

        assertThat(names).contains("Crossbow, Light", "Crossbow, Hand", "Light Hammer", "War Pick", "Dagger",
                "Dart", "Longsword", "Studded Leather", "Half Plate", "Chain Mail", "Splint", "Leather", "Plate");
        assertThat(names).doesNotContain("Shield");
    }

    @Test
    void theBlowgunKeepsItsFlatDamage() {
        CatalogItem blowgun = catalogItemRepository.findVisibleToCampaign(NO_CAMPAIGN, ItemCategory.WEAPON, null).stream()
                .filter(item -> item.getWeaponStats().getBaseWeapon().getWeaponType() == WeaponType.BLOWGUN)
                .findFirst()
                .orElseThrow();

        WeaponDamage damage = blowgun.getWeaponStats().getDamages().get(0);
        assertThat(damage.getAmount()).isZero();
        assertThat(damage.getBaseDamage()).isEqualTo(1);
        assertThat(blowgun.getWeaponStats().getAttackAbility()).isEqualTo(Ability.DEX);
    }
}
