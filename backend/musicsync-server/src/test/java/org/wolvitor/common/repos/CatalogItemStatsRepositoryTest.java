package org.wolvitor.common.repos;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.wolvitor.Inventory.entities.BaseArmor;
import org.wolvitor.Inventory.entities.BaseWeapon;
import org.wolvitor.Inventory.entities.ItemArmorStats;
import org.wolvitor.Inventory.entities.ItemWeaponStats;
import org.wolvitor.Inventory.entities.WeaponDamage;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ArmorClassification;
import org.wolvitor.enums.ArmorType;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;
import org.wolvitor.enums.WeaponProperty;
import org.wolvitor.enums.WeaponType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class CatalogItemStatsRepositoryTest {

    @Autowired
    private CatalogItemRepository catalogItemRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private BaseArmor hide() {
        return entityManager.persist(new BaseArmor(null, ArmorType.HIDE, ArmorClassification.MEDIUM, 12, Ability.DEX,
                2, 0, null, false, 12.0, new BigDecimal("10.00")));
    }

    private BaseWeapon longsword() {
        return entityManager.persist(new BaseWeapon(null, WeaponType.LONGSWORD, true, false, DamageDie.D8, 1, null,
                DamageTypes.SLASHING, Set.of(WeaponProperty.VERSATILE), null, null, DamageDie.D10, 1, 3.0,
                new BigDecimal("15.00")));
    }

    private CatalogItem armorItem(BaseArmor base, String name) {
        CatalogItem item = new CatalogItem();
        item.setName(name);
        item.setCategory(ItemCategory.ARMOR);
        item.setRarity(Rarity.UNCOMMON);
        item.setCampaignId(1L);
        ItemArmorStats stats = new ItemArmorStats();
        stats.setBaseArmor(base);
        stats.setBaseAc(13);
        stats.setAbility(Ability.DEX);
        stats.setMaxAbilityBonus(2);
        stats.setFlatBonus(1);
        stats.setStealthDisadvantage(false);
        item.setArmorStats(stats);
        return item;
    }

    private CatalogItem weaponItem(BaseWeapon base, String name) {
        CatalogItem item = new CatalogItem();
        item.setName(name);
        item.setCategory(ItemCategory.WEAPON);
        item.setRarity(Rarity.RARE);
        item.setCampaignId(1L);
        ItemWeaponStats stats = new ItemWeaponStats();
        stats.setBaseWeapon(base);
        stats.setAttackAbility(Ability.STR);
        stats.setAttackModifier(1);
        stats.getProperties().add(WeaponProperty.VERSATILE);
        stats.setVersatileDie(DamageDie.D10);
        stats.setVersatileAmount(1);
        stats.getDamages().add(new WeaponDamage(DamageDie.D8, 1, null, DamageTypes.SLASHING));
        stats.getDamages().add(new WeaponDamage(DamageDie.D6, 2, 1, DamageTypes.FIRE));
        item.setWeaponStats(stats);
        return item;
    }

    @Test
    void generalItemHasValueAttunabilityAndNoStats() {
        CatalogItem potion = new CatalogItem(null, "Potion", "x".repeat(400), ItemType.MAGIC_ITEMS, Rarity.COMMON, 0.5);
        potion.setValue(new BigDecimal("12.50"));
        potion.setAttunable(true);
        Long id = catalogItemRepository.save(potion).getId();
        entityManager.flush();
        entityManager.clear();

        CatalogItem found = catalogItemRepository.findById(id).orElseThrow();
        assertThat(found.getValue()).isEqualByComparingTo("12.50");
        assertThat(found.isAttunable()).isTrue();
        assertThat(found.getDescription()).hasSize(400);
        assertThat(found.getArmorStats()).isNull();
        assertThat(found.getWeaponStats()).isNull();
    }

    @Test
    void armorItemStoresItsStatsUnderTheItemsId() {
        BaseArmor base = hide();
        Long id = catalogItemRepository.save(armorItem(base, "Hide of the Bear")).getId();
        entityManager.flush();
        entityManager.clear();

        ItemArmorStats stats = catalogItemRepository.findById(id).orElseThrow().getArmorStats();
        assertThat(stats.getId()).isEqualTo(id);
        assertThat(stats.getBaseArmor().getId()).isEqualTo(base.getId());
        assertThat(stats.getBaseAc()).isEqualTo(13);
        assertThat(stats.getAbility()).isEqualTo(Ability.DEX);
        assertThat(stats.getMaxAbilityBonus()).isEqualTo(2);
        assertThat(stats.getFlatBonus()).isEqualTo(1);
        assertThat(stats.getStrRequirement()).isNull();
    }

    @Test
    void weaponItemKeepsPropertiesAndDamageOrder() {
        Long id = catalogItemRepository.save(weaponItem(longsword(), "Flame Tongue")).getId();
        entityManager.flush();
        entityManager.clear();

        ItemWeaponStats stats = catalogItemRepository.findById(id).orElseThrow().getWeaponStats();
        assertThat(stats.getAttackAbility()).isEqualTo(Ability.STR);
        assertThat(stats.getAttackModifier()).isEqualTo(1);
        assertThat(stats.getProperties()).containsExactly(WeaponProperty.VERSATILE);
        assertThat(stats.getVersatileDie()).isEqualTo(DamageDie.D10);
        assertThat(stats.getDamages()).extracting(WeaponDamage::getDamageType)
                .containsExactly(DamageTypes.SLASHING, DamageTypes.FIRE);
        assertThat(stats.getDamages().get(1).getAmount()).isEqualTo(2);
        assertThat(stats.getDamages().get(1).getBaseDamage()).isEqualTo(1);
    }

    @Test
    void removingOrDeletingRemovesTheStatsRows() {
        BaseArmor base = hide();
        CatalogItem item = catalogItemRepository.save(armorItem(base, "Hide of the Bear"));
        CatalogItem weapon = catalogItemRepository.save(weaponItem(longsword(), "Flame Tongue"));
        entityManager.flush();

        item.setArmorStats(null);
        entityManager.flush();
        assertThat(countRows("ItemArmorStats")).isZero();

        catalogItemRepository.delete(weapon);
        entityManager.flush();
        assertThat(countRows("ItemWeaponStats")).isZero();
    }

    @Test
    void listingDoesNotQueryPerItem() {
        BaseArmor armorBase = hide();
        BaseWeapon weaponBase = longsword();
        catalogItemRepository.save(armorItem(armorBase, "Armor A"));
        catalogItemRepository.save(weaponItem(weaponBase, "Weapon A"));
        long statementsForTwoItems = statementsToListAndReadCampaignItems();

        for (int i = 0; i < 4; i++) {
            catalogItemRepository.save(armorItem(armorBase, "Armor " + i));
            catalogItemRepository.save(weaponItem(weaponBase, "Weapon " + i));
        }
        long statementsForTenItems = statementsToListAndReadCampaignItems();

        assertThat(statementsForTenItems).isEqualTo(statementsForTwoItems);
    }

    private long statementsToListAndReadCampaignItems() {
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        List<CatalogItem> items = catalogItemRepository.findVisibleToCampaign(1L, null, null);
        for (CatalogItem item : items) {
            if (item.getWeaponStats() != null) {
                item.getWeaponStats().getProperties().size();
                item.getWeaponStats().getDamages().size();
                item.getWeaponStats().getBaseWeapon().getProperties().size();
            }
            if (item.getArmorStats() != null) {
                item.getArmorStats().getBaseArmor().getArmorType();
            }
        }
        return statistics.getPrepareStatementCount();
    }

    private long countRows(String entityName) {
        return entityManager.getEntityManager()
                .createQuery("SELECT COUNT(s) FROM " + entityName + " s", Long.class)
                .getSingleResult();
    }
}
