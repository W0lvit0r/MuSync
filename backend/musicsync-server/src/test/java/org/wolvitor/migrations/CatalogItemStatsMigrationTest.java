package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.wolvitor.Inventory.entities.ItemArmorStats;
import org.wolvitor.Inventory.entities.ItemWeaponStats;
import org.wolvitor.Inventory.entities.WeaponDamage;
import org.wolvitor.Inventory.repos.BaseArmorRepository;
import org.wolvitor.Inventory.repos.BaseWeaponRepository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ArmorType;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.Rarity;
import org.wolvitor.enums.WeaponProperty;
import org.wolvitor.enums.WeaponType;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

// V7 (MUSYNC-210) on real PostgreSQL: stats rows use the item's id and are
// removed with the item, also when the item is deleted with plain SQL.
class CatalogItemStatsMigrationTest extends PostgresMigrationTestBase {

    @Autowired
    private CatalogItemRepository catalogItemRepository;

    @Autowired
    private BaseArmorRepository baseArmorRepository;

    @Autowired
    private BaseWeaponRepository baseWeaponRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void armorAndWeaponItemsRoundTripAndCascadeOnDelete() {
        CatalogItem armor = new CatalogItem();
        armor.setName("Plate of Pain");
        armor.setCategory(ItemCategory.ARMOR);
        armor.setRarity(Rarity.RARE);
        armor.setValue(new BigDecimal("1500.00"));
        ItemArmorStats armorStats = new ItemArmorStats();
        armorStats.setBaseArmor(baseArmorRepository.findByArmorType(ArmorType.PLATE).orElseThrow());
        armorStats.setBaseAc(18);
        armorStats.setStrRequirement(15);
        armorStats.setStealthDisadvantage(true);
        armor.setArmorStats(armorStats);

        CatalogItem weapon = new CatalogItem();
        weapon.setName("Longbow of Dawn");
        weapon.setCategory(ItemCategory.WEAPON);
        weapon.setRarity(Rarity.RARE);
        weapon.setAttunable(true);
        ItemWeaponStats weaponStats = new ItemWeaponStats();
        weaponStats.setBaseWeapon(baseWeaponRepository.findByWeaponType(WeaponType.LONGBOW).orElseThrow());
        weaponStats.setAttackAbility(Ability.DEX);
        weaponStats.getProperties().add(WeaponProperty.AMMUNITION);
        weaponStats.getProperties().add(WeaponProperty.HEAVY);
        weaponStats.setNormalRange(150);
        weaponStats.setLongRange(600);
        weaponStats.getDamages().add(new WeaponDamage(DamageDie.D8, 1, null, DamageTypes.PIERCING));
        weaponStats.getDamages().add(new WeaponDamage(DamageDie.D6, 1, null, DamageTypes.RADIANT));
        weapon.setWeaponStats(weaponStats);

        Long armorId = catalogItemRepository.save(armor).getId();
        Long weaponId = catalogItemRepository.save(weapon).getId();
        entityManager.flush();
        entityManager.clear();

        CatalogItem loadedWeapon = catalogItemRepository.findById(weaponId).orElseThrow();
        assertThat(loadedWeapon.isAttunable()).isTrue();
        assertThat(loadedWeapon.getWeaponStats().getProperties())
                .containsExactlyInAnyOrder(WeaponProperty.AMMUNITION, WeaponProperty.HEAVY);
        assertThat(loadedWeapon.getWeaponStats().getDamages()).extracting(WeaponDamage::getDamageType)
                .containsExactly(DamageTypes.PIERCING, DamageTypes.RADIANT);
        assertThat(catalogItemRepository.findById(armorId).orElseThrow().getArmorStats().getStrRequirement())
                .isEqualTo(15);

        entityManager.clear();
        jdbc.update("DELETE FROM catalog_items WHERE id IN (?, ?)", armorId, weaponId);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM item_armor_stats WHERE catalog_item_id = ?", Long.class, armorId)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM item_weapon_damages WHERE catalog_item_id = ?", Long.class, weaponId)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM item_weapon_properties WHERE catalog_item_id = ?", Long.class, weaponId)).isZero();
    }
}
