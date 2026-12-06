package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.DefenseEntry;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.CharacterSheet.repos.CharacterFeatRepository;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.ConditionEffect;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.CharacterSheet.CharacterConditionDTO;
import org.wolvitor.enums.ConditionEffectMode;
import org.wolvitor.enums.ConditionImmunitySource;
import org.wolvitor.enums.ConditionSource;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.Defendables;
import org.wolvitor.enums.DefenseTypes;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CharacterConditionServiceTest {

    private static final long CAMPAIGN_ID = 1L;
    private static final long DM_ID = 99L;
    private static final long OWNER_ID = 5L;
    private static final long OTHER_PLAYER_ID = 6L;
    private static final long CHARACTER_ID = 7L;

    @Mock
    private InventoryItemRepository inventoryItemRepository;
    @Mock
    private CatalogItemRepository catalogItemRepository;
    @Mock
    private CampaignRepository campaignRepository;
    @Mock
    private CharacterRepository characterRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CharacterClassEntryRepository characterClassEntryRepository;
    @Mock
    private CharacterFeatRepository characterFeatRepository;

    private CharacterConditionService service() {
        CharacterInventoryService inventoryService = new CharacterInventoryService(inventoryItemRepository,
                catalogItemRepository, campaignRepository, characterRepository, userRepository);
        return new CharacterConditionService(inventoryService, characterRepository, characterClassEntryRepository,
                characterFeatRepository);
    }

    private Character givenCampaignAndCharacter() {
        User dm = new User(DM_ID, "DM", "dm@example.invalid", null, null, true, null, null);
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(
                new Campaign(CAMPAIGN_ID, "Test Campaign", "code", List.of(dm), dm, List.of(), null)));
        Character character = new Character();
        character.setId(CHARACTER_ID);
        character.setCampaignId(CAMPAIGN_ID);
        character.setOwnerId(OWNER_ID);
        when(characterRepository.findById(CHARACTER_ID)).thenReturn(Optional.of(character));
        return character;
    }

    private static ConditionEffect conditionEffect(Conditions condition, ConditionEffectMode mode) {
        ConditionEffect effect = new ConditionEffect();
        effect.setCondition(condition);
        effect.setMode(mode);
        return effect;
    }

    private static Passive passive(long id, String name, ConditionEffect... effects) {
        Passive passive = new Passive();
        passive.setId(id);
        passive.setName(name);
        passive.setConditionEffects(new ArrayList<>(List.of(effects)));
        return passive;
    }

    private static Feature feature(long id, String name, int level, Passive... passives) {
        Feature feature = new Feature();
        feature.setId(id);
        feature.setName(name);
        feature.setLevel(level);
        feature.setPassives(new ArrayList<>(List.of(passives)));
        // The service now groups the second query's result by
        // Passive.getFeature().getId() (see passivesByFeatureId), so the
        // fixture must set the back-reference the same way a row fetched from
        // the DB would carry it.
        for (Passive passive : passives) {
            passive.setFeature(feature);
        }
        return feature;
    }

    private static Class classEntry(long id, String className, Integer level, Feature... features) {
        CharacterClass campaignClass = new CharacterClass();
        campaignClass.setId(id * 10);
        campaignClass.setCampaignId(CAMPAIGN_ID);
        campaignClass.setName(className);
        campaignClass.setFeatures(new ArrayList<>(List.of(features)));
        Class entry = new Class();
        entry.setId(id);
        entry.setName(className);
        entry.setLinkedClass(campaignClass);
        entry.setLevel(level);
        return entry;
    }

    private void givenLinkedClasses(Class... entries) {
        when(characterClassEntryRepository.findLinkedEntriesWithConditionEffects(CHARACTER_ID))
                .thenReturn(List.of(entries));
        // The service fetches passives+conditionEffects in a second query,
        // keyed by feature id (see CharacterConditionService.passivesByFeatureId).
        // Mirrors that same traversal here rather than stubbing it away, so a
        // test with no features never stubs a call the service can't make
        // (STRICT_STUBS would flag it as unnecessary).
        // A linked subclass's features ride the same query (D17).
        List<Feature> allFeatures = Arrays.stream(entries)
                .filter(entry -> entry.getLinkedClass() != null && entry.getLinkedClass().getFeatures() != null)
                .flatMap(entry -> Stream.concat(entry.getLinkedClass().getFeatures().stream(),
                        entry.getLinkedSubclass() == null
                                ? Stream.<Feature>empty()
                                : entry.getLinkedSubclass().getFeatures().stream()))
                .toList();
        if (allFeatures.isEmpty()) {
            return;
        }
        List<Long> featureIds = allFeatures.stream().map(Feature::getId).toList();
        List<Passive> passives = allFeatures.stream()
                .flatMap(feature -> feature.getPassives() == null ? Stream.empty() : feature.getPassives().stream())
                .toList();
        when(characterClassEntryRepository.findPassivesWithConditionEffectsByFeatureIds(featureIds))
                .thenReturn(passives);
    }

    // Only usable from Task 2 onward: before the traversal exists, stubbing a
    // method the code never calls trips MockitoExtension's STRICT_STUBS.
    private void givenNoLinkedClasses() {
        givenLinkedClasses();
    }

    @SuppressWarnings("unchecked")
    private static List<CharacterConditionDTO> body(ResponseEntity<?> response) {
        return (List<CharacterConditionDTO>) response.getBody();
    }

    private static CharacterConditionDTO row(List<CharacterConditionDTO> rows, Conditions condition) {
        return rows.stream().filter(r -> r.getCondition() == condition).findFirst().orElseThrow();
    }

    @Test
    void everyConditionExceptExhaustionGetsARow() {
        givenCampaignAndCharacter();
        givenNoLinkedClasses();

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(rows).hasSize(Conditions.values().length - 1);
        assertThat(rows).extracting(CharacterConditionDTO::getCondition)
                .doesNotContain(Conditions.EXHAUSTION)
                .contains(Conditions.BLINDED, Conditions.PRONE);
    }

    @Test
    void aStoredConditionIsAppliedWithManualSource() {
        Character character = givenCampaignAndCharacter();
        givenNoLinkedClasses();
        character.setConditions(Set.of(Conditions.PRONE));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(row(rows, Conditions.PRONE).isApplied()).isTrue();
        assertThat(row(rows, Conditions.PRONE).getSource()).isEqualTo(ConditionSource.MANUAL);
        assertThat(row(rows, Conditions.BLINDED).isApplied()).isFalse();
        assertThat(row(rows, Conditions.BLINDED).getSource()).isNull();
    }

    @Test
    void storedExhaustionIsNotShownAndIsNotDeleted() {
        Character character = givenCampaignAndCharacter();
        givenNoLinkedClasses();
        character.setConditions(Set.of(Conditions.EXHAUSTION));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(rows).extracting(CharacterConditionDTO::getCondition)
                .doesNotContain(Conditions.EXHAUSTION);
        assertThat(character.getConditions()).containsExactly(Conditions.EXHAUSTION);
    }

    @Test
    void anImmunityDefenseMarksTheRowImmuneFromDefense() {
        Character character = givenCampaignAndCharacter();
        givenNoLinkedClasses();
        character.getDefenses().add(new DefenseEntry(DefenseTypes.IMMUNITY, Defendables.FRIGHTENED));
        character.getDefenses().add(new DefenseEntry(DefenseTypes.RESISTANCE, Defendables.CHARMED));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(row(rows, Conditions.FRIGHTENED).isImmune()).isTrue();
        assertThat(row(rows, Conditions.FRIGHTENED).getImmuneSource())
                .isEqualTo(ConditionImmunitySource.DEFENSE);
        assertThat(row(rows, Conditions.CHARMED).isImmune()).isFalse();
        assertThat(row(rows, Conditions.CHARMED).getImmuneSource()).isNull();
    }

    @Test
    void anImmuneConditionThatIsAlsoAppliedStaysApplied() {
        Character character = givenCampaignAndCharacter();
        givenNoLinkedClasses();
        character.setConditions(Set.of(Conditions.FRIGHTENED));
        character.getDefenses().add(new DefenseEntry(DefenseTypes.IMMUNITY, Defendables.FRIGHTENED));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(row(rows, Conditions.FRIGHTENED).isApplied()).isTrue();
        assertThat(row(rows, Conditions.FRIGHTENED).isImmune()).isTrue();
    }

    @Test
    void theDmCanRead() {
        givenCampaignAndCharacter();
        givenNoLinkedClasses();

        assertThat(service().listCharacterConditions(CAMPAIGN_ID, DM_ID, CHARACTER_ID).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void aThirdPartyIsForbidden() {
        givenCampaignAndCharacter();

        ResponseEntity<?> response = service().listCharacterConditions(CAMPAIGN_ID, OTHER_PLAYER_ID, CHARACTER_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void aFeatureGrantedConditionIsAppliedWithItsSource() {
        givenCampaignAndCharacter();
        givenLinkedClasses(classEntry(1L, "Barbarian", 5,
                feature(40L, "Rage", 1, passive(50L, "Reckless",
                        conditionEffect(Conditions.FRIGHTENED, ConditionEffectMode.APPLY)))));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        CharacterConditionDTO frightened = row(rows, Conditions.FRIGHTENED);
        assertThat(frightened.isApplied()).isTrue();
        assertThat(frightened.getSource()).isEqualTo(ConditionSource.FEATURE);
        assertThat(frightened.getSourceFeatureId()).isEqualTo(40L);
        assertThat(frightened.getSourceFeatureName()).isEqualTo("Rage");
        assertThat(frightened.getSourceClassName()).isEqualTo("Barbarian");
    }

    // Character creation B2b F4: a feat counts only while the FEAT choice it
    // fills is open -- its condition is not granted and its feature never
    // reaches the passives query.
    @Test
    void aFeatOnAClosedChoiceGrantsNoCondition() {
        givenCampaignAndCharacter();
        givenNoLinkedClasses();
        Feat lucky = new Feat(70L, 1L, "Lucky (Nox)");
        Feature granted = feature(71L, "Luck Points", 1, passive(710L, "Fortunate",
                conditionEffect(Conditions.FRIGHTENED, ConditionEffectMode.APPLY)));
        granted.setFeat(lucky);
        lucky.getFeatures().add(granted);
        CharacterFeat row = new CharacterFeat(80L, null, "Lucky", lucky, 0);
        // No class of the character has this choice.
        Feature featChoice = feature(90L, "Feat", 4);
        featChoice.setKind(FeatureKind.CHOICE);
        featChoice.setSelectionType(SelectionType.FEAT);
        row.setChoiceFeature(featChoice);
        when(characterFeatRepository.findWithFeatByCharacterId(CHARACTER_ID)).thenReturn(List.of(row));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(row(rows, Conditions.FRIGHTENED).isApplied()).isFalse();
        verify(characterClassEntryRepository, never()).findPassivesWithConditionEffectsByFeatureIds(any());
    }

    // Part C2: a background's part grants its condition, under the
    // background's name.
    @Test
    void aBackgroundsActionsAndConditionsReachTheSheet() {
        Character character = givenCampaignAndCharacter();
        when(characterClassEntryRepository.findLinkedEntriesWithConditionEffects(CHARACTER_ID)).thenReturn(List.of());
        when(characterFeatRepository.findWithFeatByCharacterId(CHARACTER_ID)).thenReturn(List.of());
        Feature part = feature(71L, "Haunted", 1, passive(710L, "Haunted",
                conditionEffect(Conditions.FRIGHTENED, ConditionEffectMode.APPLY)));
        part.setKind(FeatureKind.GRANTED);
        org.wolvitor.Classes.entities.Background haunted = new org.wolvitor.Classes.entities.Background();
        haunted.setName("Haunted One");
        haunted.getFeatures().add(part);
        character.setLinkedBackground(haunted);
        when(characterClassEntryRepository.findPassivesWithConditionEffectsByFeatureIds(any()))
                .thenReturn(part.getPassives());

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        CharacterConditionDTO frightened = row(rows, Conditions.FRIGHTENED);
        assertThat(frightened.isApplied()).isTrue();
        assertThat(frightened.getSourceFeatureId()).isEqualTo(71L);
        assertThat(frightened.getSourceClassName()).isEqualTo("Haunted One");
    }

    // B2b F4, the positive side: Fighter 4 picked the ASI's "Feat" option, so
    // the feat on its FEAT choice grants its condition. No species: the level
    // sum is never queried.
    @Test
    void aFeatOnAnOpenChoiceGrantsItsCondition() {
        Character character = givenCampaignAndCharacter();
        Feature asi = feature(91L, "Ability Score Improvement", 4);
        asi.setKind(FeatureKind.CHOICE);
        asi.setSelectionType(SelectionType.OPTIONS);
        asi.getPickCounts().add(new FeaturePickCount(null, asi, 4, 1));
        Feature featOption = feature(92L, "Feat", 4);
        featOption.setKind(FeatureKind.OPTION);
        featOption.setParentFeature(asi);
        asi.getOptions().add(featOption);
        Feature featChoice = feature(93L, "Feat", 4);
        featChoice.setKind(FeatureKind.CHOICE);
        featChoice.setSelectionType(SelectionType.FEAT);
        featChoice.getPickCounts().add(new FeaturePickCount(null, featChoice, 4, 1));
        featChoice.setParentFeature(featOption);
        featOption.getOptions().add(featChoice);
        when(characterClassEntryRepository.findLinkedEntriesWithConditionEffects(CHARACTER_ID))
                .thenReturn(List.of(classEntry(60L, "Fighter", 4, asi)));
        character.getPicks().add(CharacterPick.option(character, asi, featOption));
        Feat lucky = new Feat(70L, 1L, "Lucky (Nox)");
        Feature granted = feature(71L, "Luck Points", 1, passive(710L, "Fortunate",
                conditionEffect(Conditions.FRIGHTENED, ConditionEffectMode.APPLY)));
        granted.setFeat(lucky);
        lucky.getFeatures().add(granted);
        CharacterFeat row = new CharacterFeat(80L, null, "Lucky", lucky, 0);
        row.setChoiceFeature(featChoice);
        when(characterFeatRepository.findWithFeatByCharacterId(CHARACTER_ID)).thenReturn(List.of(row));
        when(characterClassEntryRepository.findPassivesWithConditionEffectsByFeatureIds(any()))
                .thenReturn(granted.getPassives());

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        CharacterConditionDTO frightened = row(rows, Conditions.FRIGHTENED);
        assertThat(frightened.isApplied()).isTrue();
        assertThat(frightened.getSourceFeatureId()).isEqualTo(71L);
        assertThat(frightened.getSourceClassName()).isEqualTo("Lucky (Nox)");
        verify(characterClassEntryRepository, never()).sumLevelsByCharacterId(CHARACTER_ID);
    }

    // Controller ruling for Task 8: A3's condition rule (a feat-granted
    // condition reports the feat's name in sourceClassName) was untested. The
    // GRANTED part's condition must appear; the unpicked option's must not
    // (A4: only the picked option's parts are granted).
    @Test
    void aFeatGrantedConditionReportsTheFeatNameAndIgnoresUnpickedOptions() {
        givenCampaignAndCharacter();
        givenNoLinkedClasses();
        Feat lucky = new Feat(70L, 1L, "Lucky (Nox)");
        Feature granted = feature(71L, "Luck Points", 1, passive(710L, "Fortunate",
                conditionEffect(Conditions.FRIGHTENED, ConditionEffectMode.APPLY)));
        granted.setFeat(lucky);
        Feature choice = feature(72L, "Charm", 1);
        choice.setKind(FeatureKind.CHOICE);
        choice.setFeat(lucky);
        Feature picked = feature(73L, "Clover", 1);
        picked.setKind(FeatureKind.OPTION);
        Feature unpicked = feature(74L, "Horseshoe", 1, passive(740L, "Unlucky",
                conditionEffect(Conditions.POISONED, ConditionEffectMode.APPLY)));
        unpicked.setKind(FeatureKind.OPTION);
        picked.setParentFeature(choice);
        unpicked.setParentFeature(choice);
        choice.getOptions().addAll(List.of(picked, unpicked));
        lucky.getFeatures().addAll(List.of(granted, choice));
        CharacterFeat row = new CharacterFeat(80L, null, "Lucky", lucky, 0);
        row.getPicks().add(CharacterFeatPick.option(row, choice, picked));
        when(characterFeatRepository.findWithFeatByCharacterId(CHARACTER_ID)).thenReturn(List.of(row));
        // The GRANTED part (71) and the picked option (73) join the one
        // passives query; the unpicked option (74) never reaches it.
        when(characterClassEntryRepository.findPassivesWithConditionEffectsByFeatureIds(List.of(71L, 73L)))
                .thenReturn(granted.getPassives());

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        CharacterConditionDTO frightened = row(rows, Conditions.FRIGHTENED);
        assertThat(frightened.isApplied()).isTrue();
        assertThat(frightened.getSource()).isEqualTo(ConditionSource.FEATURE);
        assertThat(frightened.getSourceFeatureId()).isEqualTo(71L);
        assertThat(frightened.getSourceFeatureName()).isEqualTo("Luck Points");
        assertThat(frightened.getSourceClassName()).isEqualTo("Lucky (Nox)");
        assertThat(row(rows, Conditions.POISONED).isApplied()).isFalse();
    }

    @Test
    void featureBeatsManualWhenBothApply() {
        Character character = givenCampaignAndCharacter();
        character.setConditions(Set.of(Conditions.FRIGHTENED));
        givenLinkedClasses(classEntry(1L, "Barbarian", 5,
                feature(40L, "Rage", 1, passive(50L, "Reckless",
                        conditionEffect(Conditions.FRIGHTENED, ConditionEffectMode.APPLY)))));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(row(rows, Conditions.FRIGHTENED).getSource()).isEqualTo(ConditionSource.FEATURE);
    }

    @Test
    void aFeatureAboveTheEntryLevelGrantsNothing() {
        givenCampaignAndCharacter();
        givenLinkedClasses(classEntry(1L, "Barbarian", 2,
                feature(41L, "Late Bloomer", 9, passive(51L, "Terrify",
                        conditionEffect(Conditions.FRIGHTENED, ConditionEffectMode.APPLY)))));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(row(rows, Conditions.FRIGHTENED).isApplied()).isFalse();
    }

    @Test
    void aNullLevelEntryGrantsNothing() {
        givenCampaignAndCharacter();
        givenLinkedClasses(classEntry(1L, "Barbarian", null,
                feature(40L, "Rage", 1, passive(50L, "Reckless",
                        conditionEffect(Conditions.FRIGHTENED, ConditionEffectMode.APPLY)))));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(row(rows, Conditions.FRIGHTENED).isApplied()).isFalse();
    }

    @Test
    void aMulticlassedCharacterIsFilteredPerEntry() {
        givenCampaignAndCharacter();
        givenLinkedClasses(
                classEntry(1L, "Barbarian", 5,
                        feature(40L, "Rage", 5, passive(50L, "Reckless",
                                conditionEffect(Conditions.FRIGHTENED, ConditionEffectMode.APPLY)))),
                classEntry(2L, "Rogue", 2,
                        feature(42L, "Vanish", 5, passive(52L, "Fade",
                                conditionEffect(Conditions.INVISIBLE, ConditionEffectMode.APPLY)))));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(row(rows, Conditions.FRIGHTENED).isApplied()).isTrue();
        assertThat(row(rows, Conditions.INVISIBLE).isApplied()).isFalse();
    }

    @Test
    void theLowestLevelThenIdFeatureWinsTheSource() {
        givenCampaignAndCharacter();
        givenLinkedClasses(classEntry(1L, "Barbarian", 9,
                feature(45L, "Later Feature", 5, passive(55L, "B",
                        conditionEffect(Conditions.PRONE, ConditionEffectMode.APPLY))),
                feature(44L, "Earlier Feature", 1, passive(54L, "A",
                        conditionEffect(Conditions.PRONE, ConditionEffectMode.APPLY)))));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(row(rows, Conditions.PRONE).getSourceFeatureName()).isEqualTo("Earlier Feature");
    }

    @Test
    void aPassiveImmuneEffectMarksTheRowImmuneFromFeature() {
        givenCampaignAndCharacter();
        givenLinkedClasses(classEntry(1L, "Barbarian", 5,
                feature(46L, "Mindless Rage", 3, passive(56L, "Unshakeable",
                        conditionEffect(Conditions.CHARMED, ConditionEffectMode.IMMUNE)))));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(row(rows, Conditions.CHARMED).isImmune()).isTrue();
        assertThat(row(rows, Conditions.CHARMED).getImmuneSource())
                .isEqualTo(ConditionImmunitySource.FEATURE);
        assertThat(row(rows, Conditions.CHARMED).isApplied()).isFalse();
    }

    // D17: the same shape as CharacterActionServiceTest's subclass case. Only
    // the subclass's level-3 GRANTED feature confers its immunity; the
    // level-5 GRANTED feature is above the entry's level, and the CHOICE is
    // a Character Creation pick (it carries a passive of its own so that
    // dropping the kind filter is observable).
    @Test
    void aLinkedSubclassConfersOnlyItsGrantedFeaturesImmunitiesUpToTheEntrysLevel() {
        givenCampaignAndCharacter();
        Class entry = classEntry(1L, "Monk", 3);
        Subclass shadow = new Subclass(70L, entry.getLinkedClass(), CAMPAIGN_ID, "Way of Shadow");
        Feature slippery = feature(71L, "Slippery", 3, passive(81L, "Hard to Hold",
                conditionEffect(Conditions.GRAPPLED, ConditionEffectMode.IMMUNE)));
        Feature fearless = feature(72L, "Fearless", 5, passive(82L, "No Fear",
                conditionEffect(Conditions.CHARMED, ConditionEffectMode.IMMUNE)));
        Feature path = feature(73L, "Shadow Path", 3, passive(83L, "Choosing",
                conditionEffect(Conditions.FRIGHTENED, ConditionEffectMode.IMMUNE)));
        path.setKind(FeatureKind.CHOICE);
        Feature step = feature(74L, "Shadow Step", 3, passive(84L, "Stepping",
                conditionEffect(Conditions.BLINDED, ConditionEffectMode.IMMUNE)));
        step.setKind(FeatureKind.OPTION);
        step.setParentFeature(path);
        path.getOptions().add(step);
        for (Feature subclassFeature : List.of(slippery, fearless, path)) {
            subclassFeature.setSubclass(shadow);
            shadow.getFeatures().add(subclassFeature);
        }
        entry.setLinkedSubclass(shadow);
        givenLinkedClasses(entry);

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(row(rows, Conditions.GRAPPLED).isImmune()).isTrue();
        assertThat(row(rows, Conditions.GRAPPLED).getImmuneSource())
                .isEqualTo(ConditionImmunitySource.FEATURE);
        assertThat(row(rows, Conditions.CHARMED).isImmune()).isFalse();
        assertThat(row(rows, Conditions.FRIGHTENED).isImmune()).isFalse();
        assertThat(row(rows, Conditions.BLINDED).isImmune()).isFalse();
    }

    // Character creation B8: the picked option of an open class choice
    // applies its condition effects, sourced to the class; the unpicked
    // option's never do. The picked option's id (41) joins the one passives
    // query after the top-level features'.
    @Test
    void pickedOptionConditionsApply() {
        Character character = givenCampaignAndCharacter();
        Feature totem = feature(40L, "Totem Spirit", 3);
        totem.setKind(FeatureKind.CHOICE);
        totem.setSelectionType(SelectionType.OPTIONS);
        totem.getPickCounts().add(new FeaturePickCount(null, totem, 3, 1));
        Feature bear = feature(41L, "Bear", 3, passive(51L, "Stubborn",
                conditionEffect(Conditions.FRIGHTENED, ConditionEffectMode.IMMUNE),
                conditionEffect(Conditions.PRONE, ConditionEffectMode.APPLY)));
        Feature wolf = feature(42L, "Wolf", 3, passive(52L, "Pack Mind",
                conditionEffect(Conditions.CHARMED, ConditionEffectMode.IMMUNE)));
        for (Feature option : List.of(bear, wolf)) {
            option.setKind(FeatureKind.OPTION);
            option.setParentFeature(totem);
            totem.getOptions().add(option);
        }
        when(characterClassEntryRepository.findLinkedEntriesWithConditionEffects(CHARACTER_ID))
                .thenReturn(List.of(classEntry(1L, "Barbarian", 3, totem)));
        when(characterClassEntryRepository.findPassivesWithConditionEffectsByFeatureIds(List.of(40L, 41L)))
                .thenReturn(bear.getPassives());
        character.getPicks().add(CharacterPick.option(character, totem, bear));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(row(rows, Conditions.FRIGHTENED).isImmune()).isTrue();
        assertThat(row(rows, Conditions.FRIGHTENED).getImmuneSource()).isEqualTo(ConditionImmunitySource.FEATURE);
        CharacterConditionDTO prone = row(rows, Conditions.PRONE);
        assertThat(prone.isApplied()).isTrue();
        assertThat(prone.getSourceFeatureId()).isEqualTo(41L);
        assertThat(prone.getSourceFeatureName()).isEqualTo("Bear");
        assertThat(prone.getSourceClassName()).isEqualTo("Barbarian");
        assertThat(row(rows, Conditions.CHARMED).isImmune()).isFalse();
    }

    @Test
    void defenseBeatsFeatureForImmunitySource() {
        Character character = givenCampaignAndCharacter();
        character.getDefenses().add(new DefenseEntry(DefenseTypes.IMMUNITY, Defendables.CHARMED));
        givenLinkedClasses(classEntry(1L, "Barbarian", 5,
                feature(46L, "Mindless Rage", 3, passive(56L, "Unshakeable",
                        conditionEffect(Conditions.CHARMED, ConditionEffectMode.IMMUNE)))));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(row(rows, Conditions.CHARMED).getImmuneSource())
                .isEqualTo(ConditionImmunitySource.DEFENSE);
    }

    @Test
    void advantageAgainstIsIgnored() {
        givenCampaignAndCharacter();
        givenLinkedClasses(classEntry(1L, "Barbarian", 5,
                feature(47L, "Danger Sense", 2, passive(57L, "Wary",
                        conditionEffect(Conditions.POISONED, ConditionEffectMode.ADVANTAGE_AGAINST)))));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(row(rows, Conditions.POISONED).isApplied()).isFalse();
        assertThat(row(rows, Conditions.POISONED).isImmune()).isFalse();
    }

    private Character givenCampaignAndCharacterForUpdate() {
        User dm = new User(DM_ID, "DM", "dm@example.invalid", null, null, true, null, null);
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(
                new Campaign(CAMPAIGN_ID, "Test Campaign", "code", List.of(dm), dm, List.of(), null)));
        Character character = new Character();
        character.setId(CHARACTER_ID);
        character.setCampaignId(CAMPAIGN_ID);
        character.setOwnerId(OWNER_ID);
        when(characterRepository.findByIdForUpdate(CHARACTER_ID)).thenReturn(Optional.of(character));
        return character;
    }

    @Test
    void applyingStoresTheConditionAndReturnsTheFullProjection() {
        Character character = givenCampaignAndCharacterForUpdate();
        givenNoLinkedClasses();

        List<CharacterConditionDTO> rows = body(
                service().setCondition(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, "PRONE", true));

        assertThat(character.getConditions()).containsExactly(Conditions.PRONE);
        assertThat(rows).hasSize(Conditions.values().length - 1);
        assertThat(row(rows, Conditions.PRONE).isApplied()).isTrue();
    }

    @Test
    void applyingTwiceIsIdempotent() {
        Character character = givenCampaignAndCharacterForUpdate();
        givenNoLinkedClasses();
        CharacterConditionService service = service();

        service.setCondition(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, "PRONE", true);
        ResponseEntity<?> second = service.setCondition(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, "PRONE", true);

        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(character.getConditions()).containsExactly(Conditions.PRONE);
    }

    @Test
    void unapplyingRemovesTheConditionAndIsIdempotent() {
        Character character = givenCampaignAndCharacterForUpdate();
        character.setConditions(new HashSet<>(Set.of(Conditions.PRONE)));
        givenNoLinkedClasses();
        CharacterConditionService service = service();

        service.setCondition(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, "PRONE", false);
        ResponseEntity<?> second = service.setCondition(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, "PRONE", false);

        assertThat(character.getConditions()).isEmpty();
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void theDmCanWrite() {
        givenCampaignAndCharacterForUpdate();
        givenNoLinkedClasses();

        assertThat(service().setCondition(CAMPAIGN_ID, DM_ID, CHARACTER_ID, "PRONE", true).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void aThirdPartyCannotWrite() {
        givenCampaignAndCharacterForUpdate();

        assertThat(service().setCondition(CAMPAIGN_ID, OTHER_PLAYER_ID, CHARACTER_ID, "PRONE", true).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void anUnknownConditionIsRejected() {
        givenCampaignAndCharacterForUpdate();

        assertThat(service().setCondition(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, "NOT_A_CONDITION", true).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void exhaustionIsRejected() {
        givenCampaignAndCharacterForUpdate();

        assertThat(service().setCondition(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, "EXHAUSTION", true).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void applyingAnImmuneConditionIsAConflict() {
        Character character = givenCampaignAndCharacterForUpdate();
        character.getDefenses().add(new DefenseEntry(DefenseTypes.IMMUNITY, Defendables.FRIGHTENED));
        givenNoLinkedClasses();

        assertThat(service().setCondition(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, "FRIGHTENED", true).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(character.getConditions()).isEmpty();
    }

    @Test
    void unapplyingAFeatureGrantedConditionIsAConflict() {
        Character character = givenCampaignAndCharacterForUpdate();
        givenLinkedClasses(classEntry(1L, "Barbarian", 5,
                feature(40L, "Rage", 1, passive(50L, "Reckless",
                        conditionEffect(Conditions.FRIGHTENED, ConditionEffectMode.APPLY)))));

        assertThat(service().setCondition(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, "FRIGHTENED", false).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(character.getConditions()).isEmpty();
    }

    // A PUT of a condition already granted by a Feature must not write a
    // manual row: the row already reports applied/FEATURE, and a manual copy
    // underneath it would be a ghost the caller could never remove (DELETE of
    // a Feature-granted condition is rejected) -- see IMPORTANT 3 of the
    // MUSYNC-257 final review. This is the no-op resolution: 200, unchanged
    // projection, nothing added to character.conditions.
    @Test
    void applyingAnAlreadyFeatureGrantedConditionIsANoOpThatWritesNoManualRow() {
        Character character = givenCampaignAndCharacterForUpdate();
        givenLinkedClasses(classEntry(1L, "Barbarian", 5,
                feature(40L, "Rage", 1, passive(50L, "Reckless",
                        conditionEffect(Conditions.FRIGHTENED, ConditionEffectMode.APPLY)))));

        ResponseEntity<?> response = service().setCondition(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID, "FRIGHTENED", true);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<CharacterConditionDTO> rows = body(response);
        assertThat(row(rows, Conditions.FRIGHTENED).isApplied()).isTrue();
        assertThat(row(rows, Conditions.FRIGHTENED).getSource()).isEqualTo(ConditionSource.FEATURE);
        assertThat(character.getConditions()).isEmpty();
    }
}
