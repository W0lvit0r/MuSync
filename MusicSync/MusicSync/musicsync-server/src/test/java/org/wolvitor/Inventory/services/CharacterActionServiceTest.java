package org.wolvitor.Inventory.services;

import org.junit.jupiter.api.BeforeEach;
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
import org.wolvitor.CharacterSheet.entities.CharacterUseState;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.CharacterSheet.repos.CharacterFeatRepository;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.repos.CharacterUseStateRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.FeatureUseRow;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.Classes.UseRowDTO;
import org.wolvitor.dtos.Inventory.CharacterActionDTO;
import org.wolvitor.enums.ActionSourceType;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.UsesSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CharacterActionServiceTest {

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
    @Mock
    private CharacterUseStateRepository characterUseStateRepository;

    private CharacterActionService service() {
        CharacterInventoryService inventoryService = new CharacterInventoryService(inventoryItemRepository,
                catalogItemRepository, campaignRepository, characterRepository, userRepository);
        return new CharacterActionService(inventoryService, inventoryItemRepository, characterClassEntryRepository,
                characterFeatRepository, characterUseStateRepository);
    }

    // E2: no use-state rows by default -- every test that reaches row
    // assembly calls this once, so it's stubbed lenient here rather than
    // repeated in every test; tests that care about featureUsed override it.
    @BeforeEach
    void givenNoUseStateByDefault() {
        lenient().when(characterUseStateRepository.findByCharacter_Id(CHARACTER_ID)).thenReturn(List.of());
    }

    // No linked classes by default; tests that exercise feature rows override
    // this stub with real class entries.
    private void givenNoLinkedClasses() {
        when(characterClassEntryRepository.findByCharacter_IdAndLinkedClassIsNotNullOrderByIdAsc(CHARACTER_ID))
                .thenReturn(List.of());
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

    private static Action action(long id, CatalogItem item, String description, boolean weaponAttack, boolean requiresAttunement) {
        Action action = new Action(id, null, ActionType.ACTION, weaponAttack, description, null, null, null, null, null,
                new ArrayList<>());
        action.setCatalogItem(item);
        action.setWeaponAttack(weaponAttack);
        action.setRequiresAttunement(requiresAttunement);
        item.getActions().add(action);
        return action;
    }

    private static CatalogItem dagger() {
        CatalogItem dagger = new CatalogItem();
        dagger.setId(20L);
        dagger.setName("Dagger");
        dagger.setCategory(ItemCategory.WEAPON);
        dagger.setRarity(Rarity.COMMON);
        action(200L, dagger, "Dagger", true, false);
        return dagger;
    }

    private static CatalogItem flameTongue() {
        CatalogItem sword = new CatalogItem();
        sword.setId(21L);
        sword.setName("Flame Tongue");
        sword.setCategory(ItemCategory.WEAPON);
        sword.setRarity(Rarity.RARE);
        sword.setAttunable(true);
        action(212L, sword, "Ignite", false, true);
        action(211L, sword, "Parry", false, false);
        action(210L, sword, "Flame Tongue", true, false);
        return sword;
    }

    private static InventoryItem entry(long id, CatalogItem item, int quantity, boolean attuned) {
        InventoryItem entry = new InventoryItem(id, CAMPAIGN_ID, OWNER_ID, item, quantity);
        entry.setCharacterId(CHARACTER_ID);
        entry.setStackable(!item.isAttunable());
        entry.setAttuned(attuned);
        return entry;
    }

    @SuppressWarnings("unchecked")
    private static List<CharacterActionDTO> body(ResponseEntity<?> response) {
        return (List<CharacterActionDTO>) response.getBody();
    }

    @Test
    void oneSetOfActionsPerEntryWithTheWeaponAttackFirst() {
        givenCampaignAndCharacter();
        givenNoLinkedClasses();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of(
                entry(30L, dagger(), 5, false),
                entry(31L, flameTongue(), 1, true)));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(actions).extracting(dto -> dto.getAction().getDescription())
                .containsExactly("Dagger", "Flame Tongue", "Parry", "Ignite");
        assertThat(actions.get(0).getSourceType()).isEqualTo(ActionSourceType.ITEM);
        assertThat(actions.get(0).getInventoryEntryId()).isEqualTo(30L);
        assertThat(actions.get(0).getCatalogItemId()).isEqualTo(20L);
        assertThat(actions.get(0).getItemName()).isEqualTo("Dagger");
        assertThat(actions.get(0).getAction().isWeaponAttack()).isTrue();
        assertThat(actions.get(3).getAction().isRequiresAttunement()).isTrue();
    }

    @Test
    void attunementOnlyActionsNeedAnAttunedEntry() {
        givenCampaignAndCharacter();
        givenNoLinkedClasses();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of(
                entry(31L, flameTongue(), 1, false)));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, DM_ID, CHARACTER_ID));

        assertThat(actions).extracting(dto -> dto.getAction().getDescription())
                .containsExactly("Flame Tongue", "Parry");
    }

    @Test
    void twoCopiesOfAWeaponGiveTwoAttacks() {
        givenCampaignAndCharacter();
        givenNoLinkedClasses();
        CatalogItem sword = flameTongue();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of(
                entry(31L, sword, 1, false), entry(32L, sword, 1, false)));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(actions).filteredOn(dto -> dto.getAction().isWeaponAttack())
                .extracting(CharacterActionDTO::getInventoryEntryId).containsExactly(31L, 32L);
    }

    @Test
    void strangersAreRejectedAndUnknownCharactersAre404() {
        givenCampaignAndCharacter();
        ResponseEntity<?> other = service().listCharacterActions(CAMPAIGN_ID, OTHER_PLAYER_ID, CHARACTER_ID);
        assertThat(other.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(other.getBody()).isEqualTo(Map.of("message",
                "only the character's owner or the campaign's DM can view this character's actions"));

        when(characterRepository.findById(404L)).thenReturn(Optional.empty());
        assertThat(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, 404L).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void anEmptyInventoryHasNoActions() {
        givenCampaignAndCharacter();
        givenNoLinkedClasses();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of(
                entry(33L, new CatalogItem(22L, "Torch", null, ItemType.GEAR, Rarity.COMMON, 1.0), 3, false)));

        assertThat(body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID))).isEmpty();
    }

    @Test
    void anItemRowCarriesTheItemFieldsAndNoFeatureFields() {
        givenCampaignAndCharacter();
        givenNoLinkedClasses();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of(
                entry(30L, dagger(), 5, false)));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        CharacterActionDTO row = actions.get(0);
        assertThat(row.getSourceType()).isEqualTo(ActionSourceType.ITEM);
        assertThat(row.getInventoryEntryId()).isNotNull();
        assertThat(row.getFeatureId()).isNull();
        assertThat(row.getFeatureName()).isNull();
        assertThat(row.getFeatureMaxUses()).isNull();
        assertThat(row.getFeatureRegainAt()).isNull();
        assertThat(row.getClassEntryId()).isNull();
        assertThat(row.getClassName()).isNull();
        // I4: the formula fields follow the same ITEM-row-is-null rule as
        // featureMaxUses/featureRegainAt.
        assertThat(row.getUsesSource()).isNull();
        assertThat(row.getUsesFlat()).isNull();
        assertThat(row.getUsesAbility()).isNull();
        assertThat(row.getUsesPerLevelMultiplier()).isNull();
        assertThat(row.getUseRows()).isNull();
    }

    // --- feature-side fixtures ---

    private static Class classEntry(long id, CharacterClass campaignClass, Integer level) {
        Class entry = new Class();
        entry.setId(id);
        entry.setCharacter(null);
        entry.setLinkedClass(campaignClass);
        entry.setLevel(level);
        return entry;
    }

    private static CharacterClass campaignClass(long id, String name, Feature... features) {
        CharacterClass characterClass = new CharacterClass();
        characterClass.setId(id);
        characterClass.setName(name);
        characterClass.setFeatures(new ArrayList<>(List.of(features)));
        for (Feature feature : features) {
            feature.setCharacterClass(characterClass);
        }
        return characterClass;
    }

    private static Feature feature(long id, String name, int level, Integer maxUses, RegainAt regainAt,
                                    Action... actions) {
        Feature feature = new Feature(id, null, level, "Description of " + name, maxUses, regainAt,
                new ArrayList<>(List.of(actions)), new ArrayList<>());
        feature.setName(name);
        for (Action action : actions) {
            action.setFeature(feature);
        }
        return feature;
    }

    private static Action featureAction(long id, String description) {
        return new Action(id, null, ActionType.ACTION, false, description, null, null, null, null, null,
                new ArrayList<>());
    }

    // --- I4: the uses-formula fields, additively alongside the legacy pair ---

    @Test
    void aFeatureRowCarriesTheFullUsesFormula() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of());
        Feature rage = feature(40L, "Rage", 1, null, null, featureAction(400L, "Rage"));
        rage.setUsesSource(UsesSource.PER_LEVEL);
        rage.setUsesPerLevelMultiplier(2);
        rage.setRegainAt(RegainAt.LONG_REST);
        rage.getUseRows().add(new FeatureUseRow(null, rage, 5, 3));
        CharacterClass barbarian = campaignClass(50L, "Barbarian", rage);
        when(characterClassEntryRepository.findByCharacter_IdAndLinkedClassIsNotNullOrderByIdAsc(CHARACTER_ID))
                .thenReturn(List.of(classEntry(60L, barbarian, 5)));

        CharacterActionDTO row = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID)).get(0);

        // Not FLAT -- and it also has useRows -- so the legacy alias is null,
        // matching FeatureDtoMapper.legacyMaxUses' semantics exactly (not
        // the stale bridge's, which only checked usesSource == FLAT).
        assertThat(row.getFeatureMaxUses()).isNull();
        assertThat(row.getFeatureRegainAt()).isEqualTo(RegainAt.LONG_REST);
        assertThat(row.getUsesSource()).isEqualTo(UsesSource.PER_LEVEL);
        assertThat(row.getUsesPerLevelMultiplier()).isEqualTo(2);
        assertThat(row.getUsesAbility()).isNull();
        assertThat(row.getUseRows()).extracting(UseRowDTO::getLevel, UseRowDTO::getMaxUses)
                .containsExactly(tuple(5, 3));
    }

    @Test
    void legacyMaxUsesIsNullWhenAFlatFeatureAlsoHasUseRows() {
        // The stale bridge (Task 3) only checked usesSource == FLAT, so a
        // FLAT feature with useRows would still have reported its flat
        // count -- wrong, since useRows means the flat count no longer
        // applies at every level. The shared FeatureDtoMapper.legacyMaxUses
        // helper requires useRows to be empty too.
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of());
        Feature rage = feature(40L, "Rage", 1, 2, RegainAt.LONG_REST, featureAction(400L, "Rage"));
        rage.getUseRows().add(new FeatureUseRow(null, rage, 5, 4));
        CharacterClass barbarian = campaignClass(50L, "Barbarian", rage);
        when(characterClassEntryRepository.findByCharacter_IdAndLinkedClassIsNotNullOrderByIdAsc(CHARACTER_ID))
                .thenReturn(List.of(classEntry(60L, barbarian, 5)));

        CharacterActionDTO row = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID)).get(0);

        assertThat(row.getFeatureMaxUses()).isNull();
        assertThat(row.getUsesSource()).isEqualTo(UsesSource.FLAT);
        assertThat(row.getUsesFlat()).isEqualTo(2);
    }

    // --- feats D18, A3, A4 ---

    private static Feature featPart(long id, FeatureKind kind, String name, Action... actions) {
        Feature feature = feature(id, name, 1, null, null, actions);
        feature.setKind(kind);
        return feature;
    }

    @Test
    void aLinkedFeatContributesItsGrantedPartsAndPickedOptionsOncePerRow() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of());
        givenNoLinkedClasses();
        Feat lucky = new Feat(70L, 1L, "Lucky (Nox)");
        Feature granted = featPart(71L, FeatureKind.GRANTED, "Luck Points", featureAction(710L, "Reroll"));
        granted.setFeat(lucky);
        Feature choice = featPart(72L, FeatureKind.CHOICE, "Charm");
        choice.setFeat(lucky);
        Feature picked = featPart(73L, FeatureKind.OPTION, "Clover", featureAction(730L, "Clover Luck"));
        Feature unpicked = featPart(74L, FeatureKind.OPTION, "Horseshoe", featureAction(740L, "Horseshoe Luck"));
        picked.setParentFeature(choice);
        unpicked.setParentFeature(choice);
        choice.getOptions().addAll(List.of(picked, unpicked));
        lucky.getFeatures().addAll(List.of(granted, choice));
        CharacterFeat first = new CharacterFeat(80L, null, "Lucky", lucky, 0);
        first.getPicks().add(CharacterFeatPick.option(first, choice, picked));
        CharacterFeat second = new CharacterFeat(81L, null, "Lucky", lucky, 1);
        CharacterFeat unlinked = new CharacterFeat(82L, null, "Halfling Origin", null, 2);
        when(characterFeatRepository.findWithFeatByCharacterId(CHARACTER_ID)).thenReturn(List.of(first, second, unlinked));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(actions).extracting(dto -> dto.getAction().getDescription(), CharacterActionDTO::getCharacterFeatId)
                .containsExactly(tuple("Reroll", 80L), tuple("Clover Luck", 80L), tuple("Reroll", 81L));
        assertThat(actions).allSatisfy(dto -> {
            assertThat(dto.getSourceType()).isEqualTo(ActionSourceType.FEATURE);
            assertThat(dto.getFeatId()).isEqualTo(70L);
            assertThat(dto.getClassName()).isEqualTo("Lucky (Nox)");
            assertThat(dto.getClassEntryId()).isNull();
        });
    }

    // Character creation B2b F4: a feat counts only while the FEAT choice it
    // fills is open; a feat that is not attached to a choice always counts.
    @Test
    void aFeatOnAClosedChoiceContributesNoActions() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of());
        givenNoLinkedClasses();
        Feat lucky = new Feat(70L, 1L, "Lucky (Nox)");
        Feature granted = featPart(71L, FeatureKind.GRANTED, "Luck Points", featureAction(710L, "Reroll"));
        granted.setFeat(lucky);
        lucky.getFeatures().add(granted);
        CharacterFeat fromThePdf = new CharacterFeat(80L, null, "Lucky", lucky, 0);
        CharacterFeat onAClosedChoice = new CharacterFeat(81L, null, "Lucky", lucky, 1);
        // No class of the character has this choice.
        Feature featChoice = featPart(90L, FeatureKind.CHOICE, "Feat");
        featChoice.setSelectionType(SelectionType.FEAT);
        onAClosedChoice.setChoiceFeature(featChoice);
        when(characterFeatRepository.findWithFeatByCharacterId(CHARACTER_ID))
                .thenReturn(List.of(fromThePdf, onAClosedChoice));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(actions).extracting(dto -> dto.getAction().getDescription(), CharacterActionDTO::getCharacterFeatId)
                .containsExactly(tuple("Reroll", 80L));
    }

    // Part C2: a background's granted part and picked option give actions,
    // named after the background, between the species' rows and the feats'.
    @Test
    void aBackgroundsActionsAndConditionsReachTheSheet() {
        Character character = givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of());
        givenNoLinkedClasses();
        Feature shelter = featPart(60L, FeatureKind.GRANTED, "Shelter", featureAction(600L, "Seek shelter"));
        Feature upbringing = featPart(61L, FeatureKind.CHOICE, "Upbringing");
        upbringing.setSelectionType(SelectionType.OPTIONS);
        upbringing.getPickCounts().add(new FeaturePickCount(null, upbringing, 1, 1));
        Feature picked = featPart(62L, FeatureKind.OPTION, "Picked", featureAction(620L, "Picked action"));
        picked.setParentFeature(upbringing);
        upbringing.getOptions().add(picked);
        Feature unpicked = featPart(63L, FeatureKind.OPTION, "Unpicked", featureAction(630L, "Unpicked action"));
        unpicked.setParentFeature(upbringing);
        upbringing.getOptions().add(unpicked);
        Background acolyte = new Background();
        acolyte.setId(50L);
        acolyte.setName("Acolyte");
        acolyte.getFeatures().addAll(List.of(shelter, upbringing));
        character.setLinkedBackground(acolyte);
        character.getPicks().add(CharacterPick.option(character, upbringing, picked));
        when(characterFeatRepository.findWithFeatByCharacterId(CHARACTER_ID)).thenReturn(List.of());

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(actions).extracting(dto -> dto.getAction().getDescription(), CharacterActionDTO::getClassName,
                        CharacterActionDTO::getFeatureId)
                .containsExactlyInAnyOrder(tuple("Seek shelter", "Acolyte", 60L), tuple("Picked action", "Acolyte", 62L));
    }

    // B2b F4, the positive side: a Variant-Human-shaped species has a FEAT
    // choice at level 1, so the feat on it counts. The species' own level-3
    // feature shows that the feat walk and the species walk share the one
    // level-sum query.
    @Test
    void aFeatOnAnOpenSpeciesChoiceContributesItsActions() {
        Character character = givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of());
        givenNoLinkedClasses();
        Feature featChoice = featPart(90L, FeatureKind.CHOICE, "Feat");
        featChoice.setSelectionType(SelectionType.FEAT);
        featChoice.getPickCounts().add(new FeaturePickCount(null, featChoice, 1, 1));
        Feature surge = feature(91L, "Surge", 3, null, null, featureAction(910L, "Surge"));
        Feature late = feature(92L, "Late", 5, null, null, featureAction(920L, "Late"));
        Species human = new Species(95L, null, null, "Variant Human");
        human.setFeatures(new ArrayList<>(List.of(featChoice, surge, late)));
        character.setLinkedSpecies(human);
        when(characterClassEntryRepository.sumLevelsByCharacterId(CHARACTER_ID)).thenReturn(3L);
        Feat lucky = new Feat(70L, 1L, "Lucky (Nox)");
        Feature granted = featPart(71L, FeatureKind.GRANTED, "Luck Points", featureAction(710L, "Reroll"));
        granted.setFeat(lucky);
        lucky.getFeatures().add(granted);
        CharacterFeat row = new CharacterFeat(80L, null, "Lucky", lucky, 0);
        row.setChoiceFeature(featChoice);
        when(characterFeatRepository.findWithFeatByCharacterId(CHARACTER_ID)).thenReturn(List.of(row));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(actions).extracting(dto -> dto.getAction().getDescription(), CharacterActionDTO::getCharacterFeatId)
                .containsExactly(tuple("Surge", null), tuple("Reroll", 80L));
        verify(characterClassEntryRepository, times(1)).sumLevelsByCharacterId(CHARACTER_ID);
    }

    @Test
    void aLinkedClassContributesItsFeaturesActions() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of());
        Feature rage = feature(40L, "Rage", 1, null, null, featureAction(400L, "Rage"));
        Feature reckless = feature(41L, "Reckless Attack", 3, null, null, featureAction(401L, "Reckless Attack"));
        CharacterClass barbarian = campaignClass(50L, "Barbarian", rage, reckless);
        when(characterClassEntryRepository.findByCharacter_IdAndLinkedClassIsNotNullOrderByIdAsc(CHARACTER_ID))
                .thenReturn(List.of(classEntry(60L, barbarian, 5)));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(actions).extracting(dto -> dto.getAction().getDescription())
                .containsExactly("Rage", "Reckless Attack");
        assertThat(actions).allSatisfy(dto -> assertThat(dto.getSourceType()).isEqualTo(ActionSourceType.FEATURE));
        assertThat(actions).allSatisfy(dto -> {
            assertThat(dto.getClassEntryId()).isEqualTo(60L);
            assertThat(dto.getClassName()).isEqualTo("Barbarian");
        });
    }

    @Test
    void featuresAboveTheCharactersLevelAreExcluded() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of());
        Feature low = feature(40L, "Low Feature", 1, null, null, featureAction(400L, "Low Action"));
        Feature high = feature(41L, "High Feature", 5, null, null, featureAction(401L, "High Action"));
        CharacterClass wizard = campaignClass(50L, "Wizard", low, high);
        when(characterClassEntryRepository.findByCharacter_IdAndLinkedClassIsNotNullOrderByIdAsc(CHARACTER_ID))
                .thenReturn(List.of(classEntry(60L, wizard, 2)));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(actions).extracting(dto -> dto.getAction().getDescription()).containsExactly("Low Action");
    }

    @Test
    void anUnlinkedClassEntryContributesNothing() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of(
                entry(30L, dagger(), 5, false)));
        // An entry whose linkedClass is null never comes back from the
        // repository's findByCharacter_IdAndLinkedClassIsNotNull query --
        // simulated here by an empty result, exactly as production sees it.
        givenNoLinkedClasses();

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(actions).extracting(dto -> dto.getAction().getDescription()).containsExactly("Dagger");
        assertThat(actions).allSatisfy(dto -> assertThat(dto.getSourceType()).isEqualTo(ActionSourceType.ITEM));
    }

    @Test
    void aNullLevelContributesNothing() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of());
        Feature rage = feature(40L, "Rage", 1, null, null, featureAction(400L, "Rage"));
        CharacterClass barbarian = campaignClass(50L, "Barbarian", rage);
        when(characterClassEntryRepository.findByCharacter_IdAndLinkedClassIsNotNullOrderByIdAsc(CHARACTER_ID))
                .thenReturn(List.of(classEntry(60L, barbarian, null)));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(actions).isEmpty();
    }

    @Test
    void aMulticlassedCharacterIsFilteredPerClassEntry() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of());
        Feature barbLow = feature(40L, "Rage", 1, null, null, featureAction(400L, "Rage"));
        Feature barbHigh = feature(41L, "Reckless Attack", 3, null, null, featureAction(401L, "Reckless Attack"));
        CharacterClass barbarian = campaignClass(50L, "Barbarian", barbLow, barbHigh);
        Feature rogueLow = feature(42L, "Sneak Attack", 1, null, null, featureAction(402L, "Sneak Attack"));
        Feature rogueHigh = feature(43L, "Cunning Action", 3, null, null, featureAction(403L, "Cunning Action"));
        CharacterClass rogue = campaignClass(51L, "Rogue", rogueLow, rogueHigh);
        when(characterClassEntryRepository.findByCharacter_IdAndLinkedClassIsNotNullOrderByIdAsc(CHARACTER_ID))
                .thenReturn(List.of(classEntry(60L, barbarian, 5), classEntry(61L, rogue, 2)));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(actions).extracting(dto -> dto.getAction().getDescription())
                .containsExactly("Rage", "Reckless Attack", "Sneak Attack");
        assertThat(actions).filteredOn(dto -> dto.getAction().getDescription().equals("Rage")
                        || dto.getAction().getDescription().equals("Reckless Attack"))
                .allSatisfy(dto -> {
                    assertThat(dto.getClassEntryId()).isEqualTo(60L);
                    assertThat(dto.getClassName()).isEqualTo("Barbarian");
                });
        assertThat(actions).filteredOn(dto -> dto.getAction().getDescription().equals("Sneak Attack"))
                .allSatisfy(dto -> {
                    assertThat(dto.getClassEntryId()).isEqualTo(61L);
                    assertThat(dto.getClassName()).isEqualTo("Rogue");
                });
    }

    @Test
    void aLimitedUseFeaturePopulatesUsesAndAPlainOneDoesNot() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of());
        Feature limited = feature(40L, "Rage", 1, 2, RegainAt.LONG_REST, featureAction(400L, "Rage"));
        Feature plain = feature(41L, "Unarmored Defense", 1, null, null, featureAction(401L, "Unarmored Defense"));
        CharacterClass barbarian = campaignClass(50L, "Barbarian", limited, plain);
        when(characterClassEntryRepository.findByCharacter_IdAndLinkedClassIsNotNullOrderByIdAsc(CHARACTER_ID))
                .thenReturn(List.of(classEntry(60L, barbarian, 5)));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        CharacterActionDTO limitedRow = actions.stream()
                .filter(dto -> dto.getFeatureId().equals(40L)).findFirst().orElseThrow();
        assertThat(limitedRow.getFeatureMaxUses()).isEqualTo(2);
        assertThat(limitedRow.getFeatureRegainAt()).isEqualTo(RegainAt.LONG_REST);
        CharacterActionDTO plainRow = actions.stream()
                .filter(dto -> dto.getFeatureId().equals(41L)).findFirst().orElseThrow();
        assertThat(plainRow.getFeatureMaxUses()).isNull();
        assertThat(plainRow.getFeatureRegainAt()).isNull();
    }

    @Test
    void itemRowsAreUnchangedWhenFeaturesArePresent() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of(
                entry(30L, dagger(), 5, false),
                entry(31L, flameTongue(), 1, true)));
        Feature rage = feature(40L, "Rage", 1, null, null, featureAction(400L, "Rage"));
        CharacterClass barbarian = campaignClass(50L, "Barbarian", rage);
        when(characterClassEntryRepository.findByCharacter_IdAndLinkedClassIsNotNullOrderByIdAsc(CHARACTER_ID))
                .thenReturn(List.of(classEntry(60L, barbarian, 5)));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(actions).extracting(dto -> dto.getAction().getDescription())
                .containsExactly("Dagger", "Flame Tongue", "Parry", "Ignite", "Rage");
        assertThat(actions.get(0).getSourceType()).isEqualTo(ActionSourceType.ITEM);
        assertThat(actions.get(0).getInventoryEntryId()).isEqualTo(30L);
        assertThat(actions.get(0).getCatalogItemId()).isEqualTo(20L);
        assertThat(actions.get(0).getItemName()).isEqualTo("Dagger");
        assertThat(actions.get(0).getAction().isWeaponAttack()).isTrue();
        assertThat(actions.get(3).getAction().isRequiresAttunement()).isTrue();
        assertThat(actions.get(4).getSourceType()).isEqualTo(ActionSourceType.FEATURE);
    }

    @Test
    void subActionsComeThroughWithTheirParentId() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of());
        Action parent = featureAction(400L, "Wild Shape");
        Action child = featureAction(401L, "Attack While Shaped");
        child.setParentAction(parent);
        Feature wildShape = feature(40L, "Wild Shape", 1, null, null, parent, child);
        CharacterClass druid = campaignClass(50L, "Druid", wildShape);
        when(characterClassEntryRepository.findByCharacter_IdAndLinkedClassIsNotNullOrderByIdAsc(CHARACTER_ID))
                .thenReturn(List.of(classEntry(60L, druid, 2)));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        CharacterActionDTO childRow = actions.stream()
                .filter(dto -> dto.getAction().getDescription().equals("Attack While Shaped"))
                .findFirst().orElseThrow();
        assertThat(childRow.getAction().getParentActionId()).isEqualTo(400L);
    }

    // D17: a linked subclass adds its GRANTED features up to the entry's
    // level. The level-5 GRANTED feature is above the entry's level; the
    // CHOICE and its OPTION are Character Creation picks and never reach the
    // sheet. The CHOICE carries an action of its own so that dropping the
    // kind filter is observable: an OPTION is not in Subclass.features
    // (FeatureTreeOperations gives it no root), so it alone could not show it.
    @Test
    void aLinkedSubclassContributesOnlyItsGrantedFeaturesUpToTheEntrysLevel() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of());
        CharacterClass fighter = campaignClass(50L, "Fighter");
        Subclass champion = new Subclass(70L, fighter, CAMPAIGN_ID, "Champion");
        Feature critical = feature(71L, "Improved Critical", 3, null, null, featureAction(710L, "Improved Critical"));
        Feature remarkable = feature(72L, "Remarkable Athlete", 5, null, null,
                featureAction(720L, "Remarkable Athlete"));
        Feature style = feature(73L, "Additional Fighting Style", 3, null, null, featureAction(730L, "Pick A Style"));
        style.setKind(FeatureKind.CHOICE);
        Feature archery = feature(74L, "Archery", 3, null, null, featureAction(740L, "Archery"));
        archery.setKind(FeatureKind.OPTION);
        archery.setParentFeature(style);
        style.getOptions().add(archery);
        for (Feature subclassFeature : List.of(critical, remarkable, style)) {
            subclassFeature.setSubclass(champion);
            champion.getFeatures().add(subclassFeature);
        }
        Class entry = classEntry(60L, fighter, 3);
        entry.setLinkedSubclass(champion);
        when(characterClassEntryRepository.findByCharacter_IdAndLinkedClassIsNotNullOrderByIdAsc(CHARACTER_ID))
                .thenReturn(List.of(entry));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(actions).extracting(dto -> dto.getAction().getDescription())
                .containsExactly("Improved Critical");
        assertThat(actions.get(0).getFeatureId()).isEqualTo(71L);
        assertThat(actions.get(0).getClassEntryId()).isEqualTo(60L);
    }

    // Character creation B8: the picked option of an open class choice lists
    // its actions under the class entry; the unpicked option stays out.
    @Test
    void pickedOptionActionsAreListed() {
        Character character = givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of());
        Feature maneuvers = feature(40L, "Maneuvers", 3, null, null);
        maneuvers.setKind(FeatureKind.CHOICE);
        maneuvers.setSelectionType(SelectionType.OPTIONS);
        maneuvers.getPickCounts().add(new FeaturePickCount(null, maneuvers, 3, 1));
        Feature riposte = feature(41L, "Riposte", 3, null, null, featureAction(410L, "Riposte"));
        Feature trip = feature(42L, "Trip Attack", 3, null, null, featureAction(420L, "Trip Attack"));
        for (Feature option : List.of(riposte, trip)) {
            option.setKind(FeatureKind.OPTION);
            option.setParentFeature(maneuvers);
            maneuvers.getOptions().add(option);
        }
        CharacterClass fighter = campaignClass(50L, "Fighter", maneuvers);
        when(characterClassEntryRepository.findByCharacter_IdAndLinkedClassIsNotNullOrderByIdAsc(CHARACTER_ID))
                .thenReturn(List.of(classEntry(60L, fighter, 3)));
        character.getPicks().add(CharacterPick.option(character, maneuvers, riposte));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(actions).extracting(dto -> dto.getAction().getDescription()).containsExactly("Riposte");
        assertThat(actions.get(0).getFeatureId()).isEqualTo(41L);
        assertThat(actions.get(0).getFeatureName()).isEqualTo("Riposte");
        assertThat(actions.get(0).getClassEntryId()).isEqualTo(60L);
        assertThat(actions.get(0).getClassName()).isEqualTo("Fighter");
    }

    @Test
    void aNonOwnerNonDmIsStillRejected() {
        givenCampaignAndCharacter();

        ResponseEntity<?> response = service().listCharacterActions(CAMPAIGN_ID, OTHER_PLAYER_ID, CHARACTER_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isEqualTo(Map.of("message",
                "only the character's owner or the campaign's DM can view this character's actions"));
    }

    // --- E2: featureUsed, matched by (featureId, characterFeatId) ---

    @Test
    void aFeatureRowCarriesFeatureUsedFromItsUseStateRow() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of());
        Feature rage = feature(40L, "Rage", 1, 2, RegainAt.LONG_REST, featureAction(400L, "Rage"));
        CharacterClass barbarian = campaignClass(50L, "Barbarian", rage);
        when(characterClassEntryRepository.findByCharacter_IdAndLinkedClassIsNotNullOrderByIdAsc(CHARACTER_ID))
                .thenReturn(List.of(classEntry(60L, barbarian, 5)));
        when(characterUseStateRepository.findByCharacter_Id(CHARACTER_ID))
                .thenReturn(List.of(new CharacterUseState(1L, null, rage, null, null, 2)));

        CharacterActionDTO row = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID)).get(0);

        assertThat(row.getFeatureUsed()).isEqualTo(2);
    }

    @Test
    void aFeatureWithoutAUseStateRowHasNullFeatureUsed() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of());
        Feature rage = feature(40L, "Rage", 1, null, null, featureAction(400L, "Rage"));
        CharacterClass barbarian = campaignClass(50L, "Barbarian", rage);
        when(characterClassEntryRepository.findByCharacter_IdAndLinkedClassIsNotNullOrderByIdAsc(CHARACTER_ID))
                .thenReturn(List.of(classEntry(60L, barbarian, 5)));

        CharacterActionDTO row = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID)).get(0);

        assertThat(row.getFeatureUsed()).isNull();
    }

    // A3/A4: two copies of a repeatable feat each carry their own counter --
    // the use-state rows are told apart by characterFeatId, not just
    // featureId, so copy 80L and copy 81L must not share a count.
    @Test
    void twoCopiesOfARepeatableFeatMapTheirOwnUseStateCounters() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of());
        givenNoLinkedClasses();
        Feat lucky = new Feat(70L, 1L, "Lucky (Nox)");
        Feature granted = featPart(71L, FeatureKind.GRANTED, "Luck Points", featureAction(710L, "Reroll"));
        granted.setFeat(lucky);
        lucky.getFeatures().add(granted);
        CharacterFeat first = new CharacterFeat(80L, null, "Lucky", lucky, 0);
        CharacterFeat second = new CharacterFeat(81L, null, "Lucky", lucky, 1);
        when(characterFeatRepository.findWithFeatByCharacterId(CHARACTER_ID)).thenReturn(List.of(first, second));
        when(characterUseStateRepository.findByCharacter_Id(CHARACTER_ID)).thenReturn(List.of(
                new CharacterUseState(1L, null, granted, null, first, 1),
                new CharacterUseState(2L, null, granted, null, second, 3)));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(actions).extracting(CharacterActionDTO::getCharacterFeatId, CharacterActionDTO::getFeatureUsed)
                .containsExactly(tuple(80L, 1), tuple(81L, 3));
    }
}
