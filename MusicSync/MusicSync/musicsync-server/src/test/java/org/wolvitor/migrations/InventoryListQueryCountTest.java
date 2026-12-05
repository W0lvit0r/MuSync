package org.wolvitor.migrations;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.services.CharacterConditionService;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.ConditionEffect;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Inventory.entities.BaseArmor;
import org.wolvitor.Inventory.entities.BaseWeapon;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.entities.ItemArmorStats;
import org.wolvitor.Inventory.entities.ItemWeaponStats;
import org.wolvitor.Inventory.entities.WeaponDamage;
import org.wolvitor.Inventory.repos.BaseArmorRepository;
import org.wolvitor.Inventory.repos.BaseWeaponRepository;
import org.wolvitor.Inventory.services.CharacterActionService;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.Inventory.services.WeaponAttackActionSync;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.CharacterSheet.CharacterConditionDTO;
import org.wolvitor.dtos.Inventory.AddInventoryItemRequestDTO;
import org.wolvitor.dtos.Inventory.CharacterActionDTO;
import org.wolvitor.dtos.Inventory.InventoryItemDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionSourceType;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ConditionEffectMode;
import org.wolvitor.enums.ConditionImmunitySource;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.Rarity;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.TimeUnit;
import org.wolvitor.enums.ValueSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

// The inventory lists (a character's inventory -- also the response of every
// inventory change --, the Party Inventory and the character's actions) map
// every entry's full item: stats, bases, properties, damages, actions with
// their damages, passives with their effects. Their statement count must not
// grow with the number of entries.
@Import({CharacterInventoryService.class, CharacterActionService.class, WeaponAttackActionSync.class,
        CharacterConditionService.class})
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class InventoryListQueryCountTest extends PostgresMigrationTestBase {

    // Measured highest count of the pinned calls: 21 when the class runs
    // alone, 22 in full-suite runs (the species actions call), plus 3 of
    // headroom; the equality assertions between the small and the large
    // fixture are the real N+1 guard, this is only a sanity ceiling.
    // Character creation B1: 21 rather than 20 -- the actions and the conditions
    // calls each load the character's picks (Character.picks, one statement,
    // also for a character without picks). Measured: every actions and
    // conditions count below rose by exactly that one (the species actions
    // call 20 -> 21, the feat actions call 29 -> 30); the inventory lists and
    // the add stayed where they were.
    private static final long MAX_STATEMENTS = 25;

    @Autowired
    private CharacterInventoryService inventoryService;
    @Autowired
    private CharacterActionService actionService;
    @Autowired
    private CharacterConditionService conditionService;
    @Autowired
    private WeaponAttackActionSync weaponAttackActionSync;
    @Autowired
    private BaseWeaponRepository baseWeaponRepository;
    @Autowired
    private BaseArmorRepository baseArmorRepository;
    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private record Fixture(Long campaignId, Long ownerId, Long characterId, int entries) {
    }

    @Test
    void theInventoryListsTakeTheSameNumberOfStatementsFor5And30Entries() {
        Fixture small = seed("small", 5);
        Fixture large = seed("large", 30);

        long inventorySmall = statementsFor(() -> inventoryOf(small));
        long inventoryLarge = statementsFor(() -> inventoryOf(large));
        long partySmall = statementsFor(() -> partyInventoryOf(small));
        long partyLarge = statementsFor(() -> partyInventoryOf(large));
        long actionsSmall = statementsFor(() -> actionsOf(small));
        long actionsLarge = statementsFor(() -> actionsOf(large));
        long addSmall = statementsFor(() -> addToAStack(small));
        long addLarge = statementsFor(() -> addToAStack(large));

        // Measured on PostgreSQL 16: 12, 12, 12 and 16 statements for both sizes,
        // with the linked class's Feature/Action count now scaling with
        // `entries` like the item count does (5 vs. 30 features) -- so this
        // equality can actually fail if the feature-side fetch strategy
        // regresses to one query per feature (confirmed: reverting
        // Feature.actions to default lazy loading made actionsSmall/Large
        // diverge to 19/69) (before class Feature actions (BE-4): 12, 12, 7,
        // 16; before the entity graph: 31/160, 31/160, 23/105, 33/162).
        assertThat(inventoryLarge).isEqualTo(inventorySmall).isLessThanOrEqualTo(MAX_STATEMENTS);
        assertThat(partyLarge).isEqualTo(partySmall).isLessThanOrEqualTo(MAX_STATEMENTS);
        assertThat(actionsLarge).isEqualTo(actionsSmall).isLessThanOrEqualTo(MAX_STATEMENTS);
        assertThat(addLarge).isEqualTo(addSmall).isLessThanOrEqualTo(MAX_STATEMENTS);
    }

    // A multiclassed character must cost the same as a single-classed one: a
    // naive implementation lazy-loads campaignClass.features once per entry,
    // which passes with one class and degrades with two.
    @Test
    void theConditionsProjectionTakesTheSameNumberOfStatementsForOneAndTwoClasses() {
        Fixture oneClass = seed("one-class", 5);
        Fixture twoClasses = seed("two-classes", 5);
        addSecondClassEntry(twoClasses);

        long single = statementsFor(() -> conditionsOf(oneClass, false));
        long multi = statementsFor(() -> conditionsOf(twoClasses, true));

        assertThat(single).isLessThanOrEqualTo(MAX_STATEMENTS);
        assertThat(multi).isEqualTo(single);
    }

    // D17 / A3: a linked subclass's features cost a constant number of extra
    // statements -- one SUBSELECT for the subclass features, one for their
    // actions (or passives) -- never one per subclass feature. Both fixtures
    // have the same 5-feature class and 5 items; only the subclass's feature
    // count differs (5 vs. 30), so the equality fails if loading them
    // regresses to a query per feature.
    @Test
    void theActionsAndConditionsCostTheSameFor5And30SubclassFeatures() {
        Fixture small = seed("sub-small", 5);
        Fixture large = seed("sub-large", 5);
        linkSubclassWithFeatures(small, 5);
        linkSubclassWithFeatures(large, 30);

        long actionsSmall = statementsFor(() -> subclassActionsOf(small, 5));
        long actionsLarge = statementsFor(() -> subclassActionsOf(large, 30));
        long conditionsSmall = statementsFor(() -> conditionsOf(small, true));
        long conditionsLarge = statementsFor(() -> conditionsOf(large, true));

        // Measured on PostgreSQL 16: actions 15/15, conditions 8/8 for 5/30
        // subclass features -- against 12 and 7 for the same fixture without
        // a subclass (the existing tests above). So a linked subclass costs a
        // constant +3 on actions (SUBSELECTs over its features and their
        // action trees) and +1 on conditions (its
        // features; their passives ride the one existing passive query).
        // "Identical to no subclass" would need two bags fetch-joined (A3).
        assertThat(actionsLarge).isEqualTo(actionsSmall).isLessThanOrEqualTo(MAX_STATEMENTS);
        assertThat(conditionsLarge).isEqualTo(conditionsSmall).isLessThanOrEqualTo(MAX_STATEMENTS);
    }

    // Species D13 / A3: a linked species' features cost a constant number of
    // extra statements -- never one per species feature. Both fixtures have
    // the same 5-feature class; only the species' feature count differs.
    // Measured on PostgreSQL 16: actions 17/17, conditions 10/10 for 5/30
    // species features -- against 12 and 7 for the same fixture with no
    // species linked (the base test above): a linked species costs a
    // constant +5 on actions (its own item/class rows, plus the species'
    // GRANTED-feature/action fetches and the extra sumLevelsByCharacterId
    // query) and +3 on conditions (the same level-sum query, its features'
    // ids folded into the existing passives query, and the species grants
    // stream).
    @Test
    void theActionsAndConditionsCostTheSameFor5And30SpeciesFeatures() {
        Fixture small = seed("sp-small", 5);
        Fixture large = seed("sp-large", 5);
        linkSpeciesWithFeatures(small, 5);
        linkSpeciesWithFeatures(large, 30);

        long actionsSmall = statementsFor(() -> speciesActionsOf(small, 5));
        long actionsLarge = statementsFor(() -> speciesActionsOf(large, 30));
        long conditionsSmall = statementsFor(() -> speciesConditionsOf(small));
        long conditionsLarge = statementsFor(() -> speciesConditionsOf(large));

        assertThat(actionsLarge).isEqualTo(actionsSmall).isLessThanOrEqualTo(MAX_STATEMENTS);
        assertThat(conditionsLarge).isEqualTo(conditionsSmall).isLessThanOrEqualTo(MAX_STATEMENTS);
    }

    // Like conditionsOf(fixture, true), but also asserts that the level-20
    // Capstone feature's condition (POISONED, distinct from the level-1
    // features' GRAPPLED) never shows up as immune -- the level-5 character
    // in this test must not receive it. A shared GRAPPLED/IMMUNE on every
    // species feature (Capstone included) would pass conditionsOf's plain
    // GRAPPLED check even with the level gate in
    // CharacterConditionService.speciesGrants removed entirely, since every
    // other level-1 feature already grants that same immunity.
    private int speciesConditionsOf(Fixture fixture) {
        List<CharacterConditionDTO> rows = body(conditionService.listCharacterConditions(
                fixture.campaignId(), fixture.ownerId(), fixture.characterId()));
        assertThat(rows).hasSize(Conditions.values().length - 1);
        CharacterConditionDTO grappled = rows.stream()
                .filter(row -> row.getCondition() == Conditions.GRAPPLED)
                .findFirst()
                .orElseThrow();
        assertThat(grappled.isImmune()).isTrue();
        assertThat(grappled.getImmuneSource()).isEqualTo(ConditionImmunitySource.FEATURE);
        CharacterConditionDTO poisoned = rows.stream()
                .filter(row -> row.getCondition() == Conditions.POISONED)
                .findFirst()
                .orElseThrow();
        assertThat(poisoned.isImmune()).isFalse();
        return rows.size();
    }

    // Species rows carry the species' name and id and no class entry (A1).
    private int speciesActionsOf(Fixture fixture, int speciesFeatures) {
        List<CharacterActionDTO> actions = checkedActionsOf(fixture);
        assertThat(actions).filteredOn(action -> action.getFeatureName() != null
                        && action.getFeatureName().startsWith("Species Feature "))
                .hasSize(speciesFeatures)
                .allSatisfy(action -> {
                    assertThat(action.getClassEntryId()).isNull();
                    assertThat(action.getSpeciesId()).isNotNull();
                    assertThat(action.getClassName()).startsWith("Species ");
                });
        assertThat(actions).noneMatch(action -> "Capstone".equals(action.getFeatureName()));
        return actions.size();
    }

    // A campaign leaf species linked to the fixture's character, with `count`
    // GRANTED level-1 features, each with one action and one passive IMMUNE
    // to GRAPPLED; plus one level-20 feature the character (level 5) must
    // NOT get.
    private void linkSpeciesWithFeatures(Fixture fixture, int count) {
        Species species = new Species(null, fixture.campaignId(), null, "Species " + fixture.characterId());
        entityManager.persist(species);
        for (int i = 0; i <= count; i++) {
            boolean tooHigh = i == count;
            Feature feature = new Feature(null, null, tooHigh ? 20 : 1, "d", null, null,
                    new ArrayList<>(), new ArrayList<>());
            feature.setName(tooHigh ? "Capstone" : "Species Feature " + i);
            feature.setSpecies(species);
            Action action = new Action(null, feature, ActionType.ACTION, false, "Species Action " + i,
                    null, null, null, null, null, new ArrayList<>());
            action.setName("Species Action " + i);
            feature.getActions().add(action);
            entityManager.persist(feature);

            Passive passive = new Passive(null, feature, "Species Passive " + i, "Hard to grab",
                    new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
            entityManager.persist(passive);
            ConditionEffect effect = new ConditionEffect();
            effect.setPassive(passive);
            // The Capstone (level 20, above the level-5 character) carries a
            // distinct condition (POISONED) from every level-1 feature's
            // GRAPPLED, so the level gate below can actually be caught by
            // asserting POISONED is not immune -- a shared condition would
            // let a removed/broken gate go unnoticed (D-2026-09-22 review).
            effect.setCondition(tooHigh ? Conditions.POISONED : Conditions.GRAPPLED);
            effect.setMode(ConditionEffectMode.IMMUNE);
            entityManager.persist(effect);
        }
        Character character = entityManager.find(Character.class, fixture.characterId());
        character.setLinkedSpecies(species);
        entityManager.flush();
    }

    // The measured actions call really maps the subclass's feature actions,
    // not just the class's (see actionsOf).
    private int subclassActionsOf(Fixture fixture, int subclassFeatures) {
        List<CharacterActionDTO> actions = checkedActionsOf(fixture);
        assertThat(actions).filteredOn(action -> action.getFeatureName() != null
                        && action.getFeatureName().startsWith("Subclass Feature "))
                .hasSize(subclassFeatures);
        return actions.size();
    }

    // A Subclass on the fixture's class entry's linked class, with `count`
    // GRANTED level-1 features, each carrying one action and one passive
    // with a ConditionEffect (IMMUNE to GRAPPLED).
    private void linkSubclassWithFeatures(Fixture fixture, int count) {
        Class classEntry = entityManager.getEntityManager()
                .createQuery("select e from Class e where e.character.id = :characterId", Class.class)
                .setParameter("characterId", fixture.characterId())
                .getSingleResult();

        Subclass subclass = new Subclass(null, classEntry.getLinkedClass(), fixture.campaignId(),
                "Subclass " + fixture.characterId());
        entityManager.persist(subclass);

        for (int i = 0; i < count; i++) {
            Feature feature = new Feature(null, null, 1, "Subclass Feature " + i, null, null,
                    new ArrayList<>(), new ArrayList<>());
            feature.setName("Subclass Feature " + i);
            feature.setSubclass(subclass);
            Action action = new Action(null, feature, ActionType.ACTION, false, "Subclass Action " + i,
                    null, null, null, null, null, new ArrayList<>());
            action.setName("Subclass Action " + i);
            feature.getActions().add(action);
            entityManager.persist(feature);

            Passive passive = new Passive(null, feature, "Subclass Passive " + i, "Hard to grab",
                    new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
            entityManager.persist(passive);
            ConditionEffect effect = new ConditionEffect();
            effect.setPassive(passive);
            effect.setCondition(Conditions.GRAPPLED);
            effect.setMode(ConditionEffectMode.IMMUNE);
            entityManager.persist(effect);
        }

        classEntry.setLinkedSubclass(subclass);
        entityManager.flush();
    }

    // Asserts real content, not just a row count, mirroring what every other
    // measured call in this file already does (see actionsOf below, which
    // checks sourceType == FEATURE and a non-null parentActionId). A bare
    // hasSize would hold even if the passive query returned nothing, the
    // fetch join dropped the features, or the groupingBy(featureId) key
    // missed -- it can't fail no matter what the traversal does. Only the
    // two-class fixture carries a real ConditionEffect (addSecondClassEntry's
    // GRAPPLED/IMMUNE on the Rogue's "Slippery" feature), so only that
    // fixture's caller asks for the content check (MUSYNC-257 final review,
    // IMPORTANT 1).
    private int conditionsOf(Fixture fixture, boolean expectGrappledImmuneFromFeature) {
        List<CharacterConditionDTO> rows = body(conditionService.listCharacterConditions(
                fixture.campaignId(), fixture.ownerId(), fixture.characterId()));
        assertThat(rows).hasSize(Conditions.values().length - 1);
        if (expectGrappledImmuneFromFeature) {
            CharacterConditionDTO grappled = rows.stream()
                    .filter(row -> row.getCondition() == Conditions.GRAPPLED)
                    .findFirst()
                    .orElseThrow();
            assertThat(grappled.isImmune()).isTrue();
            assertThat(grappled.getImmuneSource()).isEqualTo(ConditionImmunitySource.FEATURE);
        }
        return rows.size();
    }

    // A second linked class on the same character -- its own CharacterClass,
    // level and Feature, this one carrying a Passive with a ConditionEffect.
    // This does NOT mirror the class seed() builds below: seed()'s Features
    // carry actions only, with an empty passives list, so the real comparison
    // this test makes is "1 class / 0 passives" (oneClass) against "2 classes
    // / 1 passive" (twoClasses) -- still enough to catch the regression this
    // test guards against (MUSYNC-257 final review, MINOR 2).
    private void addSecondClassEntry(Fixture fixture) {
        Character character = entityManager.getEntityManager()
                .find(Character.class, fixture.characterId());

        CharacterClass secondClass = new CharacterClass();
        secondClass.setCampaignId(fixture.campaignId());
        secondClass.setName("Rogue");
        secondClass.setFeatures(new ArrayList<>());
        entityManager.persist(secondClass);

        Feature feature = new Feature();
        feature.setCharacterClass(secondClass);
        feature.setName("Slippery");
        feature.setLevel(1);
        feature.setDescription("Hard to pin down");
        feature.setActions(new ArrayList<>());
        feature.setPassives(new ArrayList<>());
        entityManager.persist(feature);

        Passive passive = new Passive(null, feature, "Evasive", "Hard to grab",
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        entityManager.persist(passive);

        ConditionEffect effect = new ConditionEffect();
        effect.setPassive(passive);
        effect.setCondition(Conditions.GRAPPLED);
        effect.setMode(ConditionEffectMode.IMMUNE);
        entityManager.persist(effect);

        Class classEntry = new Class();
        classEntry.setCharacter(character);
        classEntry.setName(secondClass.getName());
        classEntry.setLinkedClass(secondClass);
        classEntry.setLevel(3);
        entityManager.persist(classEntry);

        entityManager.flush();
    }

    // Feats D18: a character's feats cost a constant number of statements --
    // never one per feat, part, option or pick. Both fixtures have the same
    // 5-feature class; only the number of feats differs. Every feat has a
    // granted part, a Selection with a picked and an unpicked option, and a
    // nested Selection under the picked option with its own picked option.
    @Test
    void theActionsAndConditionsCostTheSameFor2And6Feats() {
        Fixture small = seed("ft-small", 5);
        Fixture large = seed("ft-large", 5);
        giveFeats(small, 2);
        giveFeats(large, 6);

        long actionsSmall = statementsFor(() -> featActionsOf(small, 2));
        long actionsLarge = statementsFor(() -> featActionsOf(large, 6));
        long conditionsSmall = statementsFor(() -> featConditionsOf(small));
        long conditionsLarge = statementsFor(() -> featConditionsOf(large));

        // Measured on PostgreSQL 16: actionsSmall/Large 24/24,
        // conditionsSmall/Large 13/13 (before E2's one-time
        // CharacterUseStateRepository.findByCharacter_Id lookup added a
        // constant +1 to the actions call: 25/25).
        assertThat(actionsLarge).isEqualTo(actionsSmall).isLessThanOrEqualTo(FEAT_MAX_STATEMENTS);
        assertThat(conditionsLarge).isEqualTo(conditionsSmall).isLessThanOrEqualTo(FEAT_MAX_STATEMENTS);
    }

    // The feat fixture adds a join-fetch query plus one SUBSELECT per tree
    // level on top of the class and item statements, so it gets its own
    // ceiling; equality between 2 and 6 feats is the real guard. +9, not +8:
    // E2 added one constant query (findByCharacter_Id) to the actions call.
    private static final long FEAT_MAX_STATEMENTS = MAX_STATEMENTS + 9;

    // D18, A3, A4: granted parts and picked options, once per feat, with the
    // feat's id and row id; the unpicked option never appears.
    private int featActionsOf(Fixture fixture, int feats) {
        List<CharacterActionDTO> actions = checkedActionsOf(fixture);
        // Filtered on featureName: item rows have none, and weapon attack
        // rows may have no description.
        for (String name : List.of("Feat Part ", "Picked Option ", "Nested Option ")) {
            assertThat(actions).filteredOn(action -> action.getFeatureName() != null
                            && action.getFeatureName().startsWith(name))
                    .hasSize(feats)
                    .allSatisfy(action -> {
                        assertThat(action.getFeatId()).isNotNull();
                        assertThat(action.getCharacterFeatId()).isNotNull();
                        assertThat(action.getClassName()).startsWith("Feat ");
                    });
        }
        assertThat(actions).noneMatch(action -> action.getFeatureName() != null
                && action.getFeatureName().startsWith("Unpicked Option "));
        return actions.size();
    }

    // GRAPPLED immunity comes from every feat's granted part; POISONED
    // immunity sits on the unpicked option and must not count.
    private int featConditionsOf(Fixture fixture) {
        List<CharacterConditionDTO> rows = body(conditionService.listCharacterConditions(
                fixture.campaignId(), fixture.ownerId(), fixture.characterId()));
        CharacterConditionDTO grappled = rows.stream()
                .filter(row -> row.getCondition() == Conditions.GRAPPLED).findFirst().orElseThrow();
        CharacterConditionDTO poisoned = rows.stream()
                .filter(row -> row.getCondition() == Conditions.POISONED).findFirst().orElseThrow();
        assertThat(grappled.isImmune()).isTrue();
        assertThat(grappled.getImmuneSource()).isEqualTo(ConditionImmunitySource.FEATURE);
        assertThat(grappled.getSourceClassName()).isNull();
        assertThat(poisoned.isImmune()).isFalse();
        return rows.size();
    }

    private void giveFeats(Fixture fixture, int count) {
        Character character = entityManager.find(Character.class, fixture.characterId());
        for (int i = 0; i < count; i++) {
            Feat feat = new Feat(null, fixture.campaignId(), "Feat " + fixture.characterId() + "-" + i);
            entityManager.persist(feat);
            Feature granted = featPart(feat, null, FeatureKind.GRANTED, "Feat Part " + i);
            featAction(granted, "Feat Action " + i);
            featImmunity(granted, "Feat Passive " + i, Conditions.GRAPPLED);
            Feature choice = featPart(feat, null, FeatureKind.CHOICE, "Feat Choice " + i);
            Feature picked = featPart(null, choice, FeatureKind.OPTION, "Picked Option " + i);
            featAction(picked, "Picked Action " + i);
            Feature nested = featPart(null, picked, FeatureKind.CHOICE, "Nested Choice " + i);
            Feature nestedOption = featPart(null, nested, FeatureKind.OPTION, "Nested Option " + i);
            featAction(nestedOption, "Nested Action " + i);
            Feature unpicked = featPart(null, choice, FeatureKind.OPTION, "Unpicked Option " + i);
            featAction(unpicked, "Unpicked Action " + i);
            featImmunity(unpicked, "Unpicked Passive " + i, Conditions.POISONED);

            CharacterFeat row = new CharacterFeat(null, character, feat.getName(), feat, i);
            entityManager.persist(row);
            entityManager.persist(CharacterFeatPick.option(row, choice, picked));
            entityManager.persist(CharacterFeatPick.option(row, nested, nestedOption));
        }
        entityManager.flush();
    }

    // A feat-owned (feat != null) or nested (parent != null) part at level 1;
    // a CHOICE gets its Selection type and one pick-count row (V31 checks).
    private Feature featPart(Feat feat, Feature parent, FeatureKind kind, String name) {
        Feature feature = new Feature(null, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        feature.setName(name);
        feature.setKind(kind);
        feature.setFeat(feat);
        feature.setParentFeature(parent);
        if (kind == FeatureKind.CHOICE) {
            feature.setSelectionType(SelectionType.OPTIONS);
            feature.getPickCounts().add(new FeaturePickCount(null, feature, 1, 1));
        }
        entityManager.persist(feature);
        return feature;
    }

    private void featAction(Feature feature, String name) {
        Action action = new Action(null, feature, ActionType.ACTION, false, name, null, null, null, null, null,
                new ArrayList<>());
        action.setName(name);
        entityManager.persist(action);
    }

    private void featImmunity(Feature feature, String name, Conditions condition) {
        Passive passive = new Passive(null, feature, name, "d", new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        entityManager.persist(passive);
        ConditionEffect effect = new ConditionEffect();
        effect.setPassive(passive);
        effect.setCondition(condition);
        effect.setMode(ConditionEffectMode.IMMUNE);
        entityManager.persist(effect);
    }

    // --- the measured calls; each one really maps what it loaded ---

    private int inventoryOf(Fixture fixture) {
        List<InventoryItemDTO> entries = body(inventoryService.getCharacterInventory(
                fixture.campaignId(), fixture.ownerId(), fixture.characterId()));
        assertThat(entries).hasSize(fixture.entries());
        assertThat(entries).anySatisfy(entry -> assertThat(entry.getCatalogItem().getWeapon()).isNotNull());
        assertThat(entries).anySatisfy(entry -> assertThat(entry.getCatalogItem().getArmor()).isNotNull());
        assertThat(entries).anySatisfy(entry -> assertThat(entry.getCatalogItem().getPassives())
                .anySatisfy(passive -> assertThat(passive.getEffects()).hasSize(2)));
        return entries.size();
    }

    private int partyInventoryOf(Fixture fixture) {
        List<InventoryItemDTO> entries = body(inventoryService.getPartyInventory(fixture.campaignId(), fixture.ownerId()));
        assertThat(entries).hasSize(fixture.entries());
        return entries.size();
    }

    private int actionsOf(Fixture fixture) {
        return checkedActionsOf(fixture).size();
    }

    private List<CharacterActionDTO> checkedActionsOf(Fixture fixture) {
        List<CharacterActionDTO> actions = body(actionService.listCharacterActions(
                fixture.campaignId(), fixture.ownerId(), fixture.characterId()));
        assertThat(actions).anySatisfy(action -> assertThat(action.getAction().isWeaponAttack()).isTrue());
        assertThat(actions).anySatisfy(action -> assertThat(action.getAction().getParentActionId()).isNotNull());
        assertThat(actions).anySatisfy(action -> assertThat(action.getAction().isRequiresAttunement()).isTrue());
        assertThat(actions).anySatisfy(action -> assertThat(action.getSourceType()).isEqualTo(ActionSourceType.FEATURE));
        return actions;
    }

    // Every inventory change answers with the whole inventory. Adding to a
    // stack first loads that item and its entry on their own, so the list
    // meets an already loaded item.
    private int addToAStack(Fixture fixture) {
        List<InventoryItemDTO> entries = body(inventoryService.getCharacterInventory(
                fixture.campaignId(), fixture.ownerId(), fixture.characterId()));
        entityManager.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        Long gearId = entries.stream()
                .filter(entry -> entry.getCatalogItem().getItemType() == ItemType.GEAR)
                .findFirst().orElseThrow()
                .getCatalogItem().getId();
        List<InventoryItemDTO> after = body(inventoryService.addItem(fixture.campaignId(), fixture.ownerId(),
                fixture.characterId(), new AddInventoryItemRequestDTO(gearId, 1)));
        assertThat(after).hasSize(fixture.entries());
        return after.size();
    }

    private long statementsFor(Supplier<Integer> call) {
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        call.get();
        long statements = statistics.getPrepareStatementCount();
        entityManager.clear();
        return statements;
    }

    @SuppressWarnings("unchecked")
    private static <T> List<T> body(ResponseEntity<?> response) {
        return (List<T>) response.getBody();
    }

    // --- fixture: n entries of n different items, cycling through a weapon,
    // an armor, a gear stack with a sub-action, and an attunable item with an
    // attunement-only attack and a passive with two effects. The Party
    // Inventory gets one entry of each item as well.

    private Fixture seed(String name, int entries) {
        User owner = entityManager.persist(new User(null, "Owner " + name, "owner-" + name + "@query-count.invalid",
                null, null, true, null, null));
        Campaign campaign = entityManager.persist(new Campaign("Query Count " + name, "code-qc-" + name,
                new ArrayList<>(List.of(owner)), owner, Collections.emptyList(),
                new SettingsEntity(null, "Query Count " + name, false)));
        Character character = new Character();
        character.setCampaignId(campaign.getId());
        character.setOwnerId(owner.getId());
        character.setName("Hoarder " + name);
        entityManager.persist(character);

        // A linked campaign class with Features and Actions that scale with
        // `entries`, exactly like the inventory items below (BE-4,
        // MUSYNC-231): a fixed feature count would make actionsLarge equal
        // actionsSmall even if the fetch strategy regressed to one query per
        // feature -- the equality has to be able to fail for it to guard
        // anything.
        CharacterClass campaignClass = new CharacterClass();
        campaignClass.setCampaignId(campaign.getId());
        campaignClass.setName("Fighter " + name);
        List<Feature> features = new ArrayList<>();
        campaignClass.setFeatures(features);
        for (int i = 0; i < entries; i++) {
            Feature feature = new Feature(null, campaignClass, i % 3 == 0 ? 1 : 3, "Feature " + i + " " + name,
                    i % 3 == 0 ? 2 : null, i % 3 == 0 ? RegainAt.LONG_REST : null, new ArrayList<>(), new ArrayList<>());
            feature.setName("Feature " + i + " " + name);
            Action action = new Action(null, feature, ActionType.ACTION, false, "Feature Action " + i + " " + name,
                    null, null, null, null, null, new ArrayList<>());
            action.setName("Feature Action " + i + " " + name);
            feature.getActions().add(action);
            features.add(feature);
        }
        entityManager.persist(campaignClass);

        Class classEntry = new Class();
        classEntry.setCharacter(character);
        classEntry.setName(campaignClass.getName());
        classEntry.setLinkedClass(campaignClass);
        classEntry.setLevel(5);
        entityManager.persist(classEntry);

        List<BaseWeapon> baseWeapons = baseWeaponRepository.findAllByOrderByIdAsc();
        List<BaseArmor> baseArmors = baseArmorRepository.findAllByOrderByIdAsc();
        int attuned = 0;
        for (int i = 0; i < entries; i++) {
            String itemName = name + " item " + i;
            CatalogItem item = switch (i % 4) {
                case 0 -> weapon(itemName, baseWeapons.get(i % baseWeapons.size()));
                case 1 -> armor(itemName, baseArmors.get(i % baseArmors.size()));
                case 2 -> gearWithSubAction(itemName);
                default -> attunableWithPassive(itemName);
            };
            item.setCampaignId(campaign.getId());
            entityManager.persist(item);

            InventoryItem entry = InventoryItem.forCharacter(campaign.getId(), owner.getId(), character.getId(),
                    item, item.isAttunable() ? 1 : 3);
            if (item.isAttunable() && attuned < 3) {
                entry.setAttuned(true);
                attuned++;
            }
            entityManager.persist(entry);

            InventoryItem partyEntry = new InventoryItem(null, campaign.getId(), InventoryItem.PARTY_USER_ID, item, 1);
            partyEntry.setStackable(!item.isAttunable());
            entityManager.persist(partyEntry);
        }
        return new Fixture(campaign.getId(), owner.getId(), character.getId(), entries);
    }

    private CatalogItem weapon(String name, BaseWeapon base) {
        CatalogItem item = item(name, ItemCategory.WEAPON, null);
        ItemWeaponStats stats = new ItemWeaponStats();
        stats.setBaseWeapon(base);
        stats.setAttackAbility(base.isRanged() ? Ability.DEX : Ability.STR);
        stats.setAttackModifier(1);
        stats.getProperties().addAll(base.getProperties());
        stats.setNormalRange(base.getNormalRange());
        stats.setLongRange(base.getLongRange());
        stats.getDamages().add(new WeaponDamage(DamageDie.D8, 1, null, DamageTypes.SLASHING));
        stats.getDamages().add(new WeaponDamage(DamageDie.D6, 1, 1, DamageTypes.FIRE));
        item.setWeaponStats(stats);
        weaponAttackActionSync.sync(item);
        return item;
    }

    private static CatalogItem armor(String name, BaseArmor base) {
        CatalogItem item = item(name, ItemCategory.ARMOR, null);
        ItemArmorStats stats = new ItemArmorStats();
        stats.setBaseArmor(base);
        stats.setBaseAc(base.getBaseAc());
        stats.setAbility(base.getAbility());
        stats.setMaxAbilityBonus(base.getMaxAbilityBonus());
        stats.setFlatBonus(1);
        stats.setStrRequirement(base.getStrRequirement());
        stats.setStealthDisadvantage(base.isStealthDisadvantage());
        item.setArmorStats(stats);
        return item;
    }

    private static CatalogItem gearWithSubAction(String name) {
        CatalogItem item = item(name, ItemCategory.GENERAL_ITEM, ItemType.GEAR);
        Action parent = itemAction(item, "Light it", false);
        Action child = itemAction(item, "Throw it", false);
        child.setParentAction(parent);
        return item;
    }

    private static CatalogItem attunableWithPassive(String name) {
        CatalogItem item = item(name, ItemCategory.GENERAL_ITEM, ItemType.MAGIC_ITEMS);
        item.setAttunable(true);
        Action bolt = itemAction(item, "Bolt", true);
        bolt.setRequiresAttunement(true);
        bolt.setMainAbility(Ability.CHA);
        bolt.setRange(60);
        bolt.setDurationAmount(1);
        bolt.setDurationUnit(TimeUnit.ROUNDS);
        bolt.getDamages().add(new Damage(null, bolt, DamageDie.D10, 2, null, DamageTypes.LIGHTNING));

        Passive passive = new Passive(null, null, "Warding", "+1 AC", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>());
        passive.setCatalogItem(item);
        passive.setRequiresAttunement(true);
        ModificationEffect bonus = new ModificationEffect();
        bonus.setPassive(passive);
        bonus.setTargetType(ModificationTargetType.ADJUSTABLE_VALUE);
        bonus.setAdjustableValue(AdjustableValue.ARMOR_CLASS);
        bonus.setType(ModificationType.BONUS);
        bonus.setValueSource(ValueSource.FLAT);
        bonus.setFlatValue(1);
        bonus.setLabel(name);
        passive.getModificationEffects().add(bonus);
        ConditionEffect immunity = new ConditionEffect();
        immunity.setPassive(passive);
        immunity.setCondition(Conditions.FRIGHTENED);
        immunity.setMode(ConditionEffectMode.IMMUNE);
        passive.getConditionEffects().add(immunity);
        item.getPassives().add(passive);
        return item;
    }

    private static CatalogItem item(String name, ItemCategory category, ItemType itemType) {
        CatalogItem item = new CatalogItem();
        item.setName(name);
        item.setCategory(category);
        item.setItemType(itemType);
        item.setRarity(Rarity.RARE);
        return item;
    }

    private static Action itemAction(CatalogItem item, String description, boolean attack) {
        Action action = new Action(null, null, ActionType.BONUS_ACTION, attack, description, null, null, null, null,
                null, new ArrayList<>());
        action.setCatalogItem(item);
        item.getActions().add(action);
        return action;
    }
}
