package org.wolvitor.Classes.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.ConditionEffect;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.ConditionEffectMode;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;
import org.wolvitor.enums.TimeUnit;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class ItemOwnedAbilitiesRepositoryTest {

    @Autowired
    private CatalogItemRepository catalogItemRepository;
    @Autowired
    private ActionRepository actionRepository;
    @Autowired
    private PassiveRepository passiveRepository;
    @Autowired
    private TestEntityManager entityManager;

    private CatalogItem ringWithAbilities() {
        CatalogItem ring = new CatalogItem(null, "Ring of Embers", null, ItemType.MAGIC_ITEMS, Rarity.RARE, 0.1);
        ring.setAttunable(true);
        ring.setCampaignId(1L);

        Action flare = new Action(null, null, ActionType.ACTION, true, "Flare", null, Ability.CHA, 30, 1,
                TimeUnit.ROUNDS, new ArrayList<>());
        flare.setCatalogItem(ring);
        flare.setRequiresAttunement(true);
        flare.getDamages().add(new Damage(null, flare, DamageDie.D6, 2, null, DamageTypes.FIRE));
        ring.getActions().add(flare);

        Passive warmth = new Passive(null, null, "Warmth", "You don't feel cold.", new ArrayList<>(),
                new ArrayList<>(), new ArrayList<>());
        warmth.setCatalogItem(ring);
        ConditionEffect effect = new ConditionEffect();
        effect.setPassive(warmth);
        effect.setCondition(Conditions.values()[0]);
        effect.setMode(ConditionEffectMode.IMMUNE);
        warmth.getConditionEffects().add(effect);
        ring.getPassives().add(warmth);
        return ring;
    }

    @Test
    void anItemSavesAndLoadsItsActionsAndPassives() {
        Long id = catalogItemRepository.save(ringWithAbilities()).getId();
        entityManager.flush();
        entityManager.clear();

        CatalogItem ring = catalogItemRepository.findById(id).orElseThrow();
        assertThat(ring.getActions()).singleElement().satisfies(action -> {
            assertThat(action.getDescription()).isEqualTo("Flare");
            assertThat(action.isRequiresAttunement()).isTrue();
            assertThat(action.getFeature()).isNull();
            assertThat(action.getCatalogItem().getId()).isEqualTo(id);
            assertThat(action.getDamages()).hasSize(1);
        });
        assertThat(ring.getPassives()).singleElement().satisfies(passive -> {
            assertThat(passive.getName()).isEqualTo("Warmth");
            assertThat(passive.isRequiresAttunement()).isFalse();
            assertThat(passive.getConditionEffects()).hasSize(1);
        });
    }

    @Test
    void deletingTheItemDeletesItsActionsAndPassivesButNotFeatureOwnedOnes() {
        CharacterClass barbarian = new CharacterClass(null, 1L, "Barbarian", new ArrayList<>(), null);
        Feature rage = new Feature(null, barbarian, 1, "Rage", null, null, new ArrayList<>(), new ArrayList<>());
        barbarian.getFeatures().add(rage);
        Action rageAction = new Action(null, rage, ActionType.BONUS_ACTION, false, "Rage", null, null, null, null,
                null, new ArrayList<>());
        rage.getActions().add(rageAction);
        Passive tough = new Passive(null, rage, "Tough", "Hard to hurt.", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>());
        rage.getPassives().add(tough);
        entityManager.persist(barbarian);

        CatalogItem ring = catalogItemRepository.save(ringWithAbilities());
        entityManager.flush();
        assertThat(actionRepository.count()).isEqualTo(2);
        assertThat(passiveRepository.count()).isEqualTo(2);

        catalogItemRepository.delete(ring);
        entityManager.flush();

        assertThat(actionRepository.findAll()).extracting(Action::getDescription).containsExactly("Rage");
        assertThat(passiveRepository.findAll()).extracting(Passive::getName).containsExactly("Tough");
        assertThat(entityManager.getEntityManager()
                .createQuery("SELECT COUNT(d) FROM Damage d", Long.class).getSingleResult()).isZero();
    }

    @Test
    void newItemsStartWithEmptyAbilityLists() {
        CatalogItem torch = new CatalogItem(null, "Torch", null, ItemType.GEAR, Rarity.COMMON, 1.0);

        assertThat(torch.getActions()).isEmpty();
        assertThat(torch.getPassives()).isEmpty();
        assertThat(List.of(torch.getActions(), torch.getPassives())).allSatisfy(list -> assertThat(list).isNotNull());
    }
}
