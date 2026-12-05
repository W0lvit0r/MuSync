package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Inventory.repos.BaseWeaponRepository;
import org.wolvitor.Inventory.services.CatalogService;
import org.wolvitor.Inventory.services.WeaponAttackActionSync;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.Inventory.CatalogItemRequestDTO;
import org.wolvitor.dtos.Inventory.WeaponDamageDTO;
import org.wolvitor.dtos.Inventory.WeaponStatsRequestDTO;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;
import org.wolvitor.enums.TimeUnit;
import org.wolvitor.enums.WeaponType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

// The riskiest item writes, flushed against the real schema (foreign keys,
// check constraints, the one-attack-per-item index): a WEAPON item with its
// @MapsId stats, element collections and cascaded attack Action + Damages,
// and deleting an item whose Actions reference each other.
@Import({CatalogService.class, WeaponAttackActionSync.class})
class CatalogItemFlushTest extends PostgresMigrationTestBase {

    @Autowired
    private CatalogService catalogService;
    @Autowired
    private BaseWeaponRepository baseWeaponRepository;
    @Autowired
    private TestEntityManager entityManager;

    private User dm;
    private Campaign campaign;

    private void givenCampaign(String code) {
        dm = entityManager.persist(new User(null, "DM", "dm-" + code + "@flush.invalid", null, null, true, null, null));
        campaign = entityManager.persist(new Campaign("Flush " + code, "code-flush-" + code,
                new ArrayList<>(List.of(dm)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Flush " + code, false)));
    }

    @Test
    void aWeaponKeepsExactlyOneAttackThatFollowsItThroughCreateUpdateAndDelete() {
        givenCampaign("weapon");
        WeaponStatsRequestDTO weapon = new WeaponStatsRequestDTO();
        weapon.setBaseWeaponId(baseWeaponRepository.findByWeaponType(WeaponType.LONGSWORD).orElseThrow().getId());
        weapon.setAttackModifier(1);
        weapon.setDamages(List.of(
                new WeaponDamageDTO(DamageDie.D8, 1, 1, DamageTypes.SLASHING),
                new WeaponDamageDTO(DamageDie.D6, 1, null, DamageTypes.FIRE)));
        CatalogItemRequestDTO create = new CatalogItemRequestDTO();
        create.setName("Ember Longsword");
        create.setCategory(ItemCategory.WEAPON);
        create.setRarity(Rarity.RARE);
        create.setWeapon(weapon);

        ResponseEntity<?> created = catalogService.createCatalogItem(campaign.getId(), dm.getId(), create);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long itemId = ((CatalogItemDTO) created.getBody()).getId();
        flushAndClear();

        Action attack = singleWeaponAttack(itemId);
        Long attackId = attack.getId();
        assertThat(attack.getDescription()).isEqualTo("Ember Longsword");
        assertThat(attack.getAttackModifier()).isEqualTo(1);
        assertThat(damagesOf(attackId)).extracting(Damage::getDie, Damage::getBaseDamage, Damage::getDamageType)
                .containsExactlyInAnyOrder(
                        tuple(DamageDie.D8, 1, DamageTypes.SLASHING),
                        tuple(DamageDie.D6, null, DamageTypes.FIRE));
        List<Long> firstDamageIds = damagesOf(attackId).stream().map(Damage::getId).toList();

        WeaponStatsRequestDTO weaponChange = new WeaponStatsRequestDTO();
        weaponChange.setAttackAbility(Ability.DEX);
        weaponChange.setDamages(List.of(new WeaponDamageDTO(DamageDie.D10, 2, null, DamageTypes.COLD)));
        CatalogItemRequestDTO update = new CatalogItemRequestDTO();
        update.setName("Frost Longsword");
        update.setWeapon(weaponChange);

        assertThat(catalogService.updateCatalogItem(campaign.getId(), dm.getId(), itemId, update).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        flushAndClear();

        Action updated = singleWeaponAttack(itemId);
        assertThat(updated.getId()).isEqualTo(attackId);
        assertThat(updated.getDescription()).isEqualTo("Frost Longsword");
        assertThat(updated.getMainAbility()).isEqualTo(Ability.DEX);
        assertThat(damagesOf(attackId)).extracting(Damage::getDie, Damage::getAmount, Damage::getDamageType)
                .containsExactly(tuple(DamageDie.D10, 2, DamageTypes.COLD));
        assertThat(countWhere("damages", "id", firstDamageIds)).isZero();
        assertThat(countRows("item_weapon_damages", itemId)).isEqualTo(1);

        assertThat(catalogService.deleteCatalogItem(campaign.getId(), dm.getId(), itemId).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        flushAndClear();

        assertThat(entityManager.find(CatalogItem.class, itemId)).isNull();
        assertThat(actionsOf(itemId)).isEmpty();
        assertThat(countWhere("damages", "action_id", List.of(attackId))).isZero();
        assertThat(countRows("item_weapon_stats", itemId)).isZero();
        assertThat(countRows("item_weapon_properties", itemId)).isZero();
        assertThat(countRows("item_weapon_damages", itemId)).isZero();
    }

    @Test
    void anItemWithAParentActionAndItsSubActionCanBeDeletedWhicheverComesFirst() {
        givenCampaign("sub-actions");
        Long parentFirst = itemWithSubAction("Staff of Sparks", true);
        Long childFirst = itemWithSubAction("Wand of Sparks", false);
        flushAndClear();
        List<Long> actionIds = new ArrayList<>();
        for (Long itemId : List.of(parentFirst, childFirst)) {
            assertThat(actionsOf(itemId)).hasSize(2)
                    .anySatisfy(action -> assertThat(action.getParentAction()).isNotNull());
            actionsOf(itemId).forEach(action -> actionIds.add(action.getId()));
        }
        flushAndClear();

        for (Long itemId : List.of(parentFirst, childFirst)) {
            assertThat(catalogService.deleteCatalogItem(campaign.getId(), dm.getId(), itemId).getStatusCode())
                    .isEqualTo(HttpStatus.OK);
            flushAndClear();

            assertThat(entityManager.find(CatalogItem.class, itemId)).isNull();
            assertThat(actionsOf(itemId)).isEmpty();
        }
        assertThat(countWhere("actions", "id", actionIds)).isZero();
        assertThat(countWhere("damages", "action_id", actionIds)).isZero();
    }

    // The sub-action is an attack with a damage, its parent a plain action.
    private Long itemWithSubAction(String name, boolean parentFirst) {
        CatalogItem item = new CatalogItem(null, name, null, ItemType.MAGIC_ITEMS, Rarity.RARE, 1.0);
        item.setCampaignId(campaign.getId());
        Action parent = new Action(null, null, ActionType.BONUS_ACTION, false, "Charge", null, null, null, null, null,
                new ArrayList<>());
        parent.setCatalogItem(item);
        Action child = new Action(null, null, ActionType.ACTION, true, "Spark", parent, Ability.INT, 30, 1,
                TimeUnit.ROUNDS, new ArrayList<>());
        child.setCatalogItem(item);
        child.getDamages().add(new Damage(null, child, DamageDie.D6, 1, null, DamageTypes.LIGHTNING));
        if (parentFirst) {
            item.getActions().add(parent);
            item.getActions().add(child);
        } else {
            item.getActions().add(child);
            item.getActions().add(parent);
        }
        return entityManager.persist(item).getId();
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private Action singleWeaponAttack(Long itemId) {
        List<Action> attacks = actionsOf(itemId).stream().filter(Action::isWeaponAttack).toList();
        assertThat(attacks).hasSize(1);
        return attacks.get(0);
    }

    private List<Action> actionsOf(Long itemId) {
        return entityManager.getEntityManager()
                .createQuery("SELECT a FROM Action a WHERE a.catalogItem.id = :itemId", Action.class)
                .setParameter("itemId", itemId)
                .getResultList();
    }

    private List<Damage> damagesOf(Long actionId) {
        return entityManager.getEntityManager()
                .createQuery("SELECT d FROM Damage d WHERE d.action.id = :actionId ORDER BY d.id", Damage.class)
                .setParameter("actionId", actionId)
                .getResultList();
    }

    private long countRows(String table, Long itemId) {
        return ((Number) entityManager.getEntityManager()
                .createNativeQuery("SELECT COUNT(*) FROM " + table + " WHERE catalog_item_id = :itemId")
                .setParameter("itemId", itemId)
                .getSingleResult()).longValue();
    }

    private long countWhere(String table, String column, List<Long> ids) {
        return ((Number) entityManager.getEntityManager()
                .createNativeQuery("SELECT COUNT(*) FROM " + table + " WHERE " + column + " IN (:ids)")
                .setParameter("ids", ids)
                .getSingleResult()).longValue();
    }
}
