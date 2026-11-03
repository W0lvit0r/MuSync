package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.derived.ActiveFeatureResolver;
import org.wolvitor.CharacterSheet.derived.CharacterChoices;
import org.wolvitor.CharacterSheet.derived.PickIndex;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.DefenseEntry;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.CharacterSheet.repos.CharacterFeatRepository;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.ConditionEffect;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.services.FeatFeatures;
import org.wolvitor.Classes.services.SpeciesFeatures;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.dtos.CharacterSheet.CharacterConditionDTO;
import org.wolvitor.enums.ConditionEffectMode;
import org.wolvitor.enums.ConditionImmunitySource;
import org.wolvitor.enums.ConditionSource;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.DefenseTypes;

import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntSupplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// The conditions a character has, and why (MUSYNC-257). A character-scoped
// projection of data that lives in three places: character_conditions (what
// someone toggled), character_defenses (immunity from the sheet) and the
// class tree reached through Class.linkedClass (features that grant
// or confer immunity to a condition).
//
// Deliberately mirrors CharacterActionService, which projects the same class
// tree for Actions -- the permission rule, the level filter and the null-level
// rule are all lifted from it rather than reinvented.
@Service
@RequiredArgsConstructor
public class CharacterConditionService {

    // EXHAUSTION is not trackable yet: Strain/Tenacity are the homebrew
    // replacement and their relationship to it is unsettled. It stays in the
    // Conditions enum -- it is also a Defendables value written by
    // BattleDefensesImporter, and it backs the DM's condition-effect dropdown.
    // Filtering it here keeps restoring it to a one-line change.
    static final Set<Conditions> HIDDEN = EnumSet.of(Conditions.EXHAUSTION);

    // Same ordering CharacterActionService.FEATURE_ORDER uses, so the Feature
    // reported as a condition's source is the same one that would be reported
    // as its Action's source.
    private static final Comparator<FeatureGrant> GRANT_ORDER = Comparator
            .comparingInt((FeatureGrant grant) -> grant.feature().getLevel())
            .thenComparing(grant -> grant.feature().getId(),
                    Comparator.nullsLast(Comparator.naturalOrder()));

    // A Feature that grants or confers immunity to a condition, paired with
    // the name to report as its source: the linked class's, or the linked
    // species' (species A1).
    private record FeatureGrant(String sourceName, Feature feature) {
    }

    private final CharacterInventoryService characterInventoryService;
    private final CharacterRepository characterRepository;
    private final CharacterClassEntryRepository characterClassEntryRepository;
    private final CharacterFeatRepository characterFeatRepository;

    public ResponseEntity<?> listCharacterConditions(Long campaignId, Long userId, Long characterId) {
        Object accessOrError = characterInventoryService.findCharacter(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterInventoryService.CharacterAccess access =
                (CharacterInventoryService.CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return CharacterInventoryService.forbidden(
                    "only the character's owner or the campaign's DM can view this character's conditions");
        }
        return ResponseEntity.ok(project(access.character()));
    }

    // Per-condition rather than a whole-set PUT: the player and the DM can both
    // toggle, and a set-based write would make every save a last-writer-wins
    // clobber of the other's change. The character row is locked for the rest
    // of the transaction by findCharacterForUpdate.
    @Transactional
    public ResponseEntity<?> setCondition(Long campaignId, Long userId, Long characterId,
                                          String conditionName, boolean applied) {
        Object accessOrError = characterInventoryService.findCharacterForUpdate(campaignId, characterId);
        if (accessOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        CharacterInventoryService.CharacterAccess access =
                (CharacterInventoryService.CharacterAccess) accessOrError;
        if (!access.isOwner(userId) && !access.isDm(userId)) {
            return CharacterInventoryService.forbidden(
                    "only the character's owner or the campaign's DM can change this character's conditions");
        }
        Conditions condition;
        try {
            condition = Conditions.valueOf(conditionName);
        } catch (IllegalArgumentException notAConstant) {
            return CharacterInventoryService.badRequest(conditionName + " is not a known condition");
        }
        // Filtered from the projection, so accepting the write would create a
        // row nothing displays.
        if (HIDDEN.contains(condition)) {
            return CharacterInventoryService.badRequest(condition.name() + " is not trackable yet");
        }

        Character character = access.character();
        List<CharacterConditionDTO> rows = project(character);
        CharacterConditionDTO row = rows.stream()
                .filter(candidate -> candidate.getCondition() == condition)
                .findFirst()
                .orElseThrow();

        // The frontend disables these controls, but a disabled control is a UI
        // convenience, not an authorization boundary.
        if (applied && row.isImmune()) {
            return conflict("this character is immune to " + condition.name());
        }
        // PUT of a condition already granted by a Feature: the row already
        // reports applied/FEATURE, so writing a manual copy on top would be a
        // ghost row nobody can ever remove through the API -- DELETE of a
        // Feature-granted condition is rejected below (and by this same
        // 409 on a later call), so the manual row would outlive the caller's
        // ability to undo it, and would still be there if the DM later
        // deletes the Feature. The spec's PUT/DELETE asymmetry (design doc,
        // "Route 2") only ever addressed DELETE; this is the PUT half of
        // that gap. A no-op is the idempotent-consistent answer here: the
        // condition is already applied, so there's nothing to change.
        if (applied && row.getSource() == ConditionSource.FEATURE) {
            return ResponseEntity.ok(rows);
        }
        if (!applied && row.getSource() == ConditionSource.FEATURE) {
            return conflict(condition.name() + " is granted by " + row.getSourceFeatureName()
                    + " and can't be removed by hand");
        }

        boolean changed = applied
                ? character.getConditions().add(condition)
                : character.getConditions().remove(condition);
        if (changed) {
            characterRepository.save(character);
        }
        return ResponseEntity.ok(project(character));
    }

    private static ResponseEntity<?> conflict(String message) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", message));
    }

    List<CharacterConditionDTO> project(Character character) {
        List<Class> linkedEntries = characterClassEntryRepository
                .findLinkedEntriesWithConditionEffects(character.getId());
        Species species = character.getLinkedSpecies();
        // Character creation B8: built once, shared by the class, species and feat walks.
        PickIndex picks = PickIndex.of(character.getPicks());
        // One level-sum query at most, shared by the species and feat walks.
        IntSupplier totalLevel = SpeciesFeatures.memoizedTotalLevel(
                () -> characterClassEntryRepository.sumLevelsByCharacterId(character.getId()));
        List<FeatureGrant> featGrants = featGrants(character, linkedEntries, totalLevel, picks);
        List<FeatureGrant> unsorted = Stream.concat(Stream.concat(
                                linkedEntries.stream().flatMap(classEntry -> featuresOf(classEntry, picks)),
                                Stream.concat(speciesGrants(species, totalLevel, picks),
                                        backgroundGrants(character.getLinkedBackground(), picks))),
                        featGrants.stream())
                .toList();
        Map<Long, List<Passive>> passivesByFeatureId = passivesByFeatureId(linkedEntries, species, unsorted);
        List<FeatureGrant> grants = unsorted.stream().sorted(GRANT_ORDER).toList();
        Map<Conditions, FeatureGrant> granted =
                grantsByCondition(grants, passivesByFeatureId, ConditionEffectMode.APPLY);
        Map<Conditions, FeatureGrant> immunities =
                grantsByCondition(grants, passivesByFeatureId, ConditionEffectMode.IMMUNE);
        return Arrays.stream(Conditions.values())
                .filter(condition -> !HIDDEN.contains(condition))
                .map(condition -> rowFor(character, condition, granted.get(condition), immunities.get(condition)))
                .toList();
    }

    // Feats D18: every linked feat's GRANTED parts and picked options, no
    // level gate; the feat's name is the source (A3). B2b F4: only the active
    // rows -- a feat on a FEAT choice counts while that choice is open.
    private List<FeatureGrant> featGrants(Character character, List<Class> linkedEntries, IntSupplier totalLevel,
                                          PickIndex picks) {
        return CharacterChoices.activeFeats(characterFeatRepository.findWithFeatByCharacterId(character.getId()),
                        linkedEntries, character.getLinkedSpecies(), totalLevel, picks).stream()
                .filter(row -> row.getFeat() != null)
                .flatMap(row -> FeatFeatures.grantedFeatures(row)
                        .map(feature -> new FeatureGrant(row.getFeat().getName(), feature)))
                .toList();
    }

    // Species D13: the linked species' GRANTED features and picked options
    // (B8) up to the total level.
    private Stream<FeatureGrant> speciesGrants(Species species, IntSupplier totalLevel, PickIndex picks) {
        if (species == null) {
            return Stream.empty();
        }
        return ActiveFeatureResolver.speciesFeatures(species, totalLevel.getAsInt(), picks)
                .map(feature -> new FeatureGrant(species.getName(), feature));
    }

    // Part C2: the linked background's granted parts and picked options. Their
    // ids reach the passives query through the grants, as a feat's do.
    private static Stream<FeatureGrant> backgroundGrants(Background background, PickIndex picks) {
        if (background == null) {
            return Stream.empty();
        }
        return ActiveFeatureResolver.backgroundFeatures(background, picks)
                .map(feature -> new FeatureGrant(background.getName(), feature));
    }

    // A second query, deliberately not folded into
    // findLinkedEntriesWithConditionEffects's fetch join: Feature.passives and
    // Passive.conditionEffects are both un-ordered List collections, and
    // fetch-joining two of them in one query throws MultipleBagFetchException.
    // Keyed by feature id (always present when a class entry has any
    // features) rather than by passive id, so this runs exactly once
    // regardless of whether any of those features actually has a passive --
    // keying by passive id would make a feature with no passives cheaper than
    // one with passives instead of costing the same. See
    // InventoryListQueryCountTest. The grants' own ids join the same single
    // query: a feat's parts (feats D18) and picked options (B8) are not
    // top-level features of a class, subclass or species.
    private Map<Long, List<Passive>> passivesByFeatureId(List<Class> linkedEntries, Species species,
                                                         List<FeatureGrant> grants) {
        Stream<Feature> speciesFeatures = species == null || species.getFeatures() == null
                ? Stream.empty() : species.getFeatures().stream();
        List<Long> featureIds = Stream.concat(Stream.concat(
                                linkedEntries.stream().flatMap(CharacterConditionService::allFeaturesOf),
                                speciesFeatures),
                        grants.stream().map(FeatureGrant::feature))
                .map(Feature::getId)
                .distinct()
                .toList();
        if (featureIds.isEmpty()) {
            return Map.of();
        }
        return characterClassEntryRepository.findPassivesWithConditionEffectsByFeatureIds(featureIds).stream()
                .collect(Collectors.groupingBy(passive -> passive.getFeature().getId()));
    }

    // Every top-level feature of the entry's class and, when one is linked,
    // of its subclass (D17) -- so the subclass features' passives come in the
    // same single findPassivesWithConditionEffectsByFeatureIds query. No kind
    // or level filter: featuresOf below does that filtering.
    private static Stream<Feature> allFeaturesOf(Class classEntry) {
        if (classEntry.getLinkedClass() == null || classEntry.getLinkedClass().getFeatures() == null) {
            return Stream.empty();
        }
        Stream<Feature> classFeatures = classEntry.getLinkedClass().getFeatures().stream();
        Subclass subclass = classEntry.getLinkedSubclass();
        if (subclass == null || subclass.getFeatures() == null) {
            return classFeatures;
        }
        return Stream.concat(classFeatures, subclass.getFeatures().stream());
    }

    // One pass over the pre-sorted grants per mode, keeping the lowest
    // (level, featureId) grant for each condition.
    private static Map<Conditions, FeatureGrant> grantsByCondition(List<FeatureGrant> grants,
                                                                   Map<Long, List<Passive>> passivesByFeatureId,
                                                                   ConditionEffectMode mode) {
        Map<Conditions, FeatureGrant> byCondition = new LinkedHashMap<>();
        grants.forEach(grant -> passivesByFeatureId.getOrDefault(grant.feature().getId(), List.of()).stream()
                .flatMap(passive -> conditionEffectsOf(passive).stream())
                .filter(effect -> effect.getMode() == mode && effect.getCondition() != null)
                .forEach(effect -> byCondition.putIfAbsent(effect.getCondition(), grant)));
        return byCondition;
    }

    // A class entry's own level gates its own Features -- a multiclassed
    // character is filtered per entry, never by another entry's level. A null
    // level yields nothing: the importer leaves it null when the PDF's level
    // text won't parse, and guessing 1 would silently grant conditions the
    // character may not have.
    //
    // D17 + B8: the class's and the linked subclass's GRANTED features and
    // the picked options of their open choices -- an unpicked CHOICE/OPTION
    // and SUBCLASS_SELECTION never reach the sheet. ActiveFeatureResolver
    // keeps the null guards: no linked class, or a class whose features are
    // null, yields nothing.
    private static Stream<FeatureGrant> featuresOf(Class classEntry, PickIndex picks) {
        return ActiveFeatureResolver.grantedClassFeatures(classEntry, picks)
                .map(feature -> new FeatureGrant(classEntry.getLinkedClass().getName(), feature));
    }

    private static List<ConditionEffect> conditionEffectsOf(Passive passive) {
        return passive.getConditionEffects() == null ? List.of() : passive.getConditionEffects();
    }

    private CharacterConditionDTO rowFor(Character character, Conditions condition,
                                         FeatureGrant granted, FeatureGrant immunity) {
        CharacterConditionDTO row = new CharacterConditionDTO();
        row.setCondition(condition);

        // FEATURE beats MANUAL: the player must not be offered an unapply
        // control that the write route would then reject with 409.
        if (granted != null) {
            row.setApplied(true);
            row.setSource(ConditionSource.FEATURE);
            row.setSourceFeatureId(granted.feature().getId());
            row.setSourceFeatureName(granted.feature().getName());
            row.setSourceClassName(granted.sourceName());
        } else if (character.getConditions().contains(condition)) {
            row.setApplied(true);
            row.setSource(ConditionSource.MANUAL);
        }

        // DEFENSE beats FEATURE. Immunity never clears `applied` -- a character
        // can be immune and still have the condition recorded, and hiding that
        // would make a stuck condition undiagnosable.
        if (hasImmunityDefense(character, condition)) {
            row.setImmune(true);
            row.setImmuneSource(ConditionImmunitySource.DEFENSE);
        } else if (immunity != null) {
            row.setImmune(true);
            row.setImmuneSource(ConditionImmunitySource.FEATURE);
        }
        return row;
    }

    // Compared by enum name, not identity: Defendables is the flattened
    // damage-types-plus-conditions enum, so its FRIGHTENED is a different
    // constant from Conditions.FRIGHTENED.
    private static boolean hasImmunityDefense(Character character, Conditions condition) {
        return character.getDefenses().stream()
                .filter(defense -> defense.getDefenseType() == DefenseTypes.IMMUNITY)
                .map(DefenseEntry::getDefendable)
                .anyMatch(defendable -> defendable != null && defendable.name().equals(condition.name()));
    }
}
