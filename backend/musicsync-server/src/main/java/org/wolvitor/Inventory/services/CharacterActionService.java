package org.wolvitor.Inventory.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.derived.ActiveFeatureResolver;
import org.wolvitor.CharacterSheet.derived.CharacterChoices;
import org.wolvitor.CharacterSheet.derived.PickIndex;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterUseState;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.CharacterSheet.repos.CharacterFeatRepository;
import org.wolvitor.CharacterSheet.repos.CharacterUseStateRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.services.AbilityDtoMapper;
import org.wolvitor.Classes.services.FeatFeatures;
import org.wolvitor.Classes.services.FeatureDtoMapper;
import org.wolvitor.Classes.services.SpeciesFeatures;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.dtos.Classes.UseRowDTO;
import org.wolvitor.dtos.Inventory.CharacterActionDTO;
import org.wolvitor.enums.ActionSourceType;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntSupplier;
import java.util.stream.Stream;

// The Actions a character has because of their inventory and their class
// Features (MUSYNC-231): one set per inventory entry (a stack of five
// daggers gives one Dagger attack), attunement-only Actions only while the
// entry is attuned, followed by every Feature Action the character's level
// grants through each of its linked classes. Party Inventory entries have no
// character and never contribute.
@Service
@RequiredArgsConstructor
public class CharacterActionService {

    // The weapon attack first, then the item's other Actions in creation order.
    private static final Comparator<Action> ACTION_ORDER = Comparator
            .comparing((Action action) -> !action.isWeaponAttack())
            .thenComparing(Action::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    // Feature rows: by class entry (repository order, i.e. entry id), then
    // feature level, then feature id, then action id -- deterministic, so
    // tests and the UI are stable.
    private static final Comparator<Feature> FEATURE_ORDER = Comparator
            .comparingInt(Feature::getLevel)
            .thenComparing(Feature::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final CharacterInventoryService characterInventoryService;
    private final InventoryItemRepository inventoryItemRepository;
    private final CharacterClassEntryRepository characterClassEntryRepository;
    private final CharacterFeatRepository characterFeatRepository;
    private final CharacterUseStateRepository characterUseStateRepository;

    // E2: matches a CharacterUseState row to its action rows. characterFeatId
    // is null for class/species/species-granted rows and non-null for
    // feat-owned counters, so two copies of a repeatable feat (A3) keep
    // separate counters instead of colliding on featureId alone.
    private record UseStateKey(Long featureId, Long characterFeatId) {
    }

    // I4: additively sets the real uses-formula fields alongside the
    // legacy featureMaxUses/featureRegainAt pair -- same FLAT-and-no-rows
    // legacy alias as FeatureDtoMapper.toDto uses for FeatureDTO.maxUses,
    // via the one shared helper (FeatureDtoMapper.legacyMaxUses) so the two
    // read paths can't drift apart on what counts as "legacy shape".
    private static void applyUses(CharacterActionDTO dto, Feature feature) {
        dto.setFeatureMaxUses(FeatureDtoMapper.legacyMaxUses(feature));
        dto.setFeatureRegainAt(feature.getRegainAt());
        dto.setUsesSource(feature.getUsesSource());
        dto.setUsesFlat(feature.getUsesFlat());
        dto.setUsesAbility(feature.getUsesAbility());
        dto.setUsesPerLevelMultiplier(feature.getUsesPerLevelMultiplier());
        dto.setUseRows(feature.getUseRows() == null ? List.of() : feature.getUseRows().stream()
                .map(r -> new UseRowDTO(r.getLevel(), r.getMaxUses()))
                .toList());
    }

    public ResponseEntity<?> listCharacterActions(Long campaignId, Long userId, Long characterId) {
        Object accessOrError = characterInventoryService.findCharacter(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterInventoryService.CharacterAccess access = (CharacterInventoryService.CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return CharacterInventoryService.forbidden(
                    "only the character's owner or the campaign's DM can view this character's actions");
        }
        Stream<CharacterActionDTO> itemRows = inventoryItemRepository.findByCharacterIdOrderByIdAsc(characterId).stream()
                .flatMap(entry -> entry.getCatalogItem().getActions().stream()
                        .filter(action -> !action.isRequiresAttunement() || entry.isAttuned())
                        .sorted(ACTION_ORDER)
                        .map(action -> itemRow(entry, action)));
        // Character creation B8: built once, shared by the class and species walks.
        PickIndex picks = PickIndex.of(access.character().getPicks());
        List<Class> linkedEntries = characterClassEntryRepository
                .findByCharacter_IdAndLinkedClassIsNotNullOrderByIdAsc(characterId);
        Stream<CharacterActionDTO> featureRows = linkedEntries.stream()
                .flatMap(classEntry -> featureRowsFor(classEntry, picks));
        // One level-sum query at most, shared by the species and feat walks.
        IntSupplier totalLevel = SpeciesFeatures.memoizedTotalLevel(
                () -> characterClassEntryRepository.sumLevelsByCharacterId(characterId));
        Stream<CharacterActionDTO> speciesRows = speciesRowsFor(access.character(), totalLevel, picks);
        Stream<CharacterActionDTO> backgroundRows = backgroundRowsFor(access.character(), picks);
        Stream<CharacterActionDTO> featRows = featRowsFor(access.character(), linkedEntries, totalLevel, picks);
        List<CharacterActionDTO> actions = Stream.concat(Stream.concat(
                Stream.concat(Stream.concat(itemRows, featureRows), speciesRows), backgroundRows), featRows).toList();
        applyFeatureUsed(actions, characterId);
        return ResponseEntity.ok(actions);
    }

    // E2: ONE query for the whole payload, mapped in-memory rather than a
    // per-row lookup. Spell-effect-scoped rows (feature null) are ignored --
    // they don't correspond to any action row here.
    private void applyFeatureUsed(List<CharacterActionDTO> actions, Long characterId) {
        Map<UseStateKey, Integer> usedByKey = new HashMap<>();
        for (CharacterUseState row : characterUseStateRepository.findByCharacter_Id(characterId)) {
            if (row.getFeature() == null) {
                continue;
            }
            Long characterFeatId = row.getCharacterFeat() == null ? null : row.getCharacterFeat().getId();
            usedByKey.put(new UseStateKey(row.getFeature().getId(), characterFeatId), row.getUsed());
        }
        for (CharacterActionDTO dto : actions) {
            if (dto.getFeatureId() != null) {
                dto.setFeatureUsed(usedByKey.get(new UseStateKey(dto.getFeatureId(), dto.getCharacterFeatId())));
            }
        }
    }

    // Species D13: the linked species' GRANTED features and picked options
    // (B8) up to the character's total level. The level sum is only queried
    // when a species is linked.
    private Stream<CharacterActionDTO> speciesRowsFor(Character character, IntSupplier totalLevel, PickIndex picks) {
        Species species = character.getLinkedSpecies();
        if (species == null) {
            return Stream.empty();
        }
        return ActiveFeatureResolver.speciesFeatures(species, totalLevel.getAsInt(), picks)
                .sorted(FEATURE_ORDER)
                .flatMap(feature -> feature.getActions().stream()
                        .sorted(Comparator.comparing(Action::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                        .map(action -> speciesRow(species, feature, action)));
    }

    private static CharacterActionDTO speciesRow(Species species, Feature feature, Action action) {
        CharacterActionDTO dto = new CharacterActionDTO();
        dto.setSourceType(ActionSourceType.FEATURE);
        dto.setFeatureId(feature.getId());
        dto.setFeatureName(feature.getName());
        applyUses(dto, feature);
        dto.setClassName(species.getName());
        dto.setSpeciesId(species.getId());
        dto.setAction(AbilityDtoMapper.toDto(action));
        return dto;
    }

    // Part C2: the linked background's granted parts and picked options, as a
    // species' rows; the row names the background.
    private static Stream<CharacterActionDTO> backgroundRowsFor(Character character, PickIndex picks) {
        Background background = character.getLinkedBackground();
        if (background == null) {
            return Stream.empty();
        }
        return ActiveFeatureResolver.backgroundFeatures(background, picks)
                .sorted(FEATURE_ORDER)
                .flatMap(feature -> feature.getActions().stream()
                        .sorted(Comparator.comparing(Action::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                        .map(action -> backgroundRow(background, feature, action)));
    }

    private static CharacterActionDTO backgroundRow(Background background, Feature feature, Action action) {
        CharacterActionDTO dto = new CharacterActionDTO();
        dto.setSourceType(ActionSourceType.FEATURE);
        dto.setFeatureId(feature.getId());
        dto.setFeatureName(feature.getName());
        applyUses(dto, feature);
        dto.setClassName(background.getName());
        dto.setAction(AbilityDtoMapper.toDto(action));
        return dto;
    }

    // A class entry's own level gates its own Features (a multiclassed
    // character is filtered per class entry, not by any other class's
    // level). A null level -- the PDF's level text didn't parse -- yields no
    // Features: guessing level 1 would silently grant abilities the
    // character may not have.
    private static Stream<CharacterActionDTO> featureRowsFor(Class classEntry, PickIndex picks) {
        if (classEntry.getLevel() == null) {
            return Stream.empty();
        }
        return ActiveFeatureResolver.grantedClassFeatures(classEntry, picks)
                .sorted(FEATURE_ORDER)
                .flatMap(feature -> feature.getActions().stream()
                        .sorted(Comparator.comparing(Action::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                        .map(action -> featureRow(classEntry, feature, action)));
    }

    // Feats D18: every linked feat's GRANTED parts plus its picked options, in
    // tree order, with no level gate. A repeatable feat taken twice
    // contributes twice (A3: told apart by characterFeatId). B2b F4: only the
    // active rows -- a feat on a FEAT choice counts while that choice is open.
    private Stream<CharacterActionDTO> featRowsFor(Character character, List<Class> linkedEntries,
                                                   IntSupplier totalLevel, PickIndex picks) {
        return CharacterChoices.activeFeats(characterFeatRepository.findWithFeatByCharacterId(character.getId()),
                        linkedEntries, character.getLinkedSpecies(), totalLevel, picks).stream()
                .filter(row -> row.getFeat() != null)
                .flatMap(row -> FeatFeatures.grantedFeatures(row)
                        .flatMap(feature -> feature.getActions().stream()
                                .sorted(Comparator.comparing(Action::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                                .map(action -> featRow(row, feature, action))));
    }

    private static CharacterActionDTO featRow(CharacterFeat row, Feature feature, Action action) {
        CharacterActionDTO dto = new CharacterActionDTO();
        dto.setSourceType(ActionSourceType.FEATURE);
        dto.setFeatureId(feature.getId());
        dto.setFeatureName(feature.getName());
        applyUses(dto, feature);
        dto.setClassName(row.getFeat().getName());
        dto.setFeatId(row.getFeat().getId());
        dto.setCharacterFeatId(row.getId());
        dto.setAction(AbilityDtoMapper.toDto(action));
        return dto;
    }

    private static CharacterActionDTO itemRow(InventoryItem entry, Action action) {
        CharacterActionDTO dto = new CharacterActionDTO();
        dto.setSourceType(ActionSourceType.ITEM);
        dto.setInventoryEntryId(entry.getId());
        dto.setCatalogItemId(entry.getCatalogItem().getId());
        dto.setItemName(entry.getCatalogItem().getName());
        dto.setAction(AbilityDtoMapper.toDto(action));
        return dto;
    }

    private static CharacterActionDTO featureRow(Class classEntry, Feature feature, Action action) {
        CharacterActionDTO dto = new CharacterActionDTO();
        dto.setSourceType(ActionSourceType.FEATURE);
        dto.setFeatureId(feature.getId());
        dto.setFeatureName(feature.getName());
        applyUses(dto, feature);
        dto.setClassEntryId(classEntry.getId());
        // The linked class, not classEntry.getName() (the character's
        // parsed class name): the linked class is what actually owns the
        // Features, its name is guaranteed non-null (ClassManagementService
        // rejects a blank name on create), and Class.name is null for every
        // row imported before BE-3's migration. getLinkedClass() is never
        // null here -- the repository query above filters on
        // LinkedClassIsNotNull.
        dto.setClassName(classEntry.getLinkedClass().getName());
        dto.setAction(AbilityDtoMapper.toDto(action));
        return dto;
    }
}
