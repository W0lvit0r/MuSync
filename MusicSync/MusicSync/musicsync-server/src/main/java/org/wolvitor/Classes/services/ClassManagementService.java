package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.Classes.utils.ClassNames;
import org.wolvitor.Spells.repos.SpellListRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.dtos.Classes.ClassCopyRequestDTO;
import org.wolvitor.dtos.Classes.ClassDTO;
import org.wolvitor.dtos.Classes.ClassReplacesRequestDTO;
import org.wolvitor.dtos.Classes.ClassRequestDTO;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.ClassSpellBudgetRowDTO;
import org.wolvitor.dtos.Classes.ClassSpellBudgetsRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.PassiveDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.dtos.Classes.UpdateClassRequestDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.EffectType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ClassManagementService {

    private final CharacterClassRepository characterClassRepository;
    private final FeatureRepository featureRepository;
    private final ActionRepository actionRepository;
    private final CampaignRepository campaignRepository;
    // Cross-module read-only dependency on Spells, purely so deleteClass can
    // answer 409 instead of letting the spell_list_classes FK throw.
    // SpellList already depends on CharacterClass in the other direction and
    // both live in musicsync-server, so there's no build-level cycle.
    private final SpellListRepository spellListRepository;
    private final PassiveRepository passiveRepository;
    // Cross-module dependency on CharacterSheet, used only to back-link a
    // character's unlinked class entry when the campaign class it was
    // parsed against gets created after the character was imported. Same
    // direction as the SpellListRepository dependency above.
    private final CharacterClassEntryRepository characterClassEntryRepository;
    // Cross-module dependency on CharacterSheet, same direction as
    // CharacterClassEntryRepository above: listClasses/getClass attach each
    // class's spell budget rows, and deleteClass must clear them before the
    // class row itself (V28's FK has no ON DELETE CASCADE for this table).
    private final ClassSpellBudgetRepository classSpellBudgetRepository;
    // Owner-independent Action/Passive/Effect validation and building
    // (MUSYNC-221), shared with ItemAbilityService.
    private final ActionPassiveRules actionPassiveRules;
    // Deep copy of a global class's feature tree for copyClass (Task 6).
    private final ClassCopier classCopier;

    public ResponseEntity<?> listClasses(Long campaignId, Long userId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can access DM-Space");
        }

        // Global (SRD) classes first, then this campaign's own -- global
        // classes are shared across every campaign and read-only here
        // (class-model-merge D1); only findInCampaign, used by every
        // mutation route below, excludes them.
        List<CharacterClass> classes = new ArrayList<>(characterClassRepository.findGlobalClasses());
        classes.addAll(characterClassRepository.findByCampaignId(campaignId));
        Map<Long, List<ClassSpellBudget>> budgets = budgetsByClass(classes);
        List<ClassDTO> dtos = classes.stream()
                .map(c -> toDto(c, budgets.getOrDefault(c.getId(), List.of())))
                .toList();
        return ResponseEntity.ok(dtos);
    }

    public ResponseEntity<?> getClass(Long campaignId, Long userId, Long classId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can access DM-Space");
        }

        // Reads also see global classes -- only mutations are campaign-only.
        Optional<CharacterClass> classOptional = findReadable(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        return ResponseEntity.ok(toDto(characterClass,
                classSpellBudgetRepository.findByCharacterClass_Id(characterClass.getId())));
    }

    // @Transactional (BE-3): this method now performs multiple writes -- the
    // class save, plus one save per unlinked entry the back-link repair
    // finds. Before BE-3 this was a single write. If a back-link save fails
    // partway through, the class must not stay committed: there's no repair
    // endpoint, rename deliberately doesn't re-run this repair, and retrying
    // the POST would 409 on the now-existing class. One transaction makes
    // that retry clean again.
    @Transactional
    public ResponseEntity<?> createClass(Long campaignId, Long userId, ClassRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can create classes");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        Optional<ResponseEntity<?>> problem = nameProblem(campaignId, request.getName(), null);
        if (problem.isPresent()) {
            return problem.get();
        }

        String trimmedName = request.getName().trim();
        CharacterClass entity = new CharacterClass(null, campaignId, trimmedName, new ArrayList<>());
        CharacterClass saved;
        try {
            // saveAndFlush, not save: two concurrent creates with the same
            // name can both pass the nameProblem check above before either
            // commits -- the DB's classes_campaign_name_key unique index is
            // the real guard, and it only throws once the statement actually
            // hits the database. A plain save() can defer that INSERT past
            // this method returning, so the exception would surface
            // somewhere unrelated instead of here as the 409 this race is
            // supposed to produce.
            saved = characterClassRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "a class named '" + trimmedName + "' already exists in this campaign"));
        }

        // Repair links for characters imported before this class existed:
        // any unlinked entry in this campaign whose parsed name matches is
        // back-filled now that the class it was waiting for exists.
        characterClassEntryRepository
                .findByLinkedClassIsNullAndNameIgnoreCaseAndCharacter_CampaignId(trimmedName, campaignId)
                .forEach(unlinkedEntry -> {
                    unlinkedEntry.setLinkedClass(saved);
                    characterClassEntryRepository.save(unlinkedEntry);
                });

        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved, List.of()));
    }

    // Named updateClass, not renameClass: this now also sets
    // casterProgression, not just name.
    public ResponseEntity<?> updateClass(Long campaignId, Long userId, Long classId, UpdateClassRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can update classes");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Optional<ResponseEntity<?>> problem = nameProblem(campaignId, request.getName(), classId);
        if (problem.isPresent()) {
            return problem.get();
        }

        // Deliberately does NOT re-run the back-link repair that createClass
        // does: a rename would have to both acquire newly-matching unlinked
        // entries and release entries that no longer match, and releasing
        // would silently strip a character's abilities. That's an accepted
        // edge, not an oversight.
        CharacterClass characterClass = classOptional.get();

        // All request validation happens here, before any field on the
        // managed entity is touched -- a 400 on a bad field must leave the
        // entity exactly as it was found. mainAbilities is the only field
        // below with validation that can still fail past this point, so it's
        // checked (without mutating) up front rather than inline with the
        // other fields.
        List<Ability> validatedAbilities = null;
        if (request.getMainAbilities() != null) {
            validatedAbilities = request.getMainAbilities();
            // Not abilities.contains(null): List.of(...)-backed lists throw
            // NPE from contains/indexOf on a null argument instead of
            // returning false, and a caller is free to hand this setter one
            // of those (Jackson itself deserializes to a plain ArrayList,
            // which is safe, but nothing else guarantees that).
            if (validatedAbilities.stream().anyMatch(Objects::isNull)
                    || new HashSet<>(validatedAbilities).size() != validatedAbilities.size()) {
                return badRequest("mainAbilities must not repeat or contain null");
            }
        }

        characterClass.setName(request.getName().trim());
        // Partial-update semantics for this one field, not full-replace:
        // null means "leave unchanged," not "clear it." This route has a
        // pre-existing caller -- the frontend's rename flow (ClassList.tsx
        // -> useClassesData.renameClass -> classesService.renameClass) --
        // that sends a PUT body containing only {name}. If null here meant
        // "clear it," every rename through that path would silently wipe
        // casterProgression and drop every spell slot for characters of
        // that class, with no error and no visible signal to the DM. There
        // is deliberately no way to set the field back to null through this
        // API: null means "nobody has decided yet," a state a class enters
        // once at creation and never needs to return to -- NONE is the
        // explicit, honest value for "this class does not cast."
        if (request.getCasterProgression() != null) {
            characterClass.setCasterProgression(request.getCasterProgression());
        }
        // Same null-means-unchanged rule as casterProgression (class-model-
        // merge Task 4), but an explicit empty mainAbilities list DOES clear
        // it -- there's no "unset" state to protect here the way NONE vs.
        // null protects casterProgression, so full-replace-when-present is
        // the natural semantics for a list field.
        if (validatedAbilities != null) {
            characterClass.getMainAbilities().clear();
            characterClass.getMainAbilities().addAll(validatedAbilities);
        }
        if (request.getHitDie() != null) {
            characterClass.setHitDie(request.getHitDie());
        }
        CharacterClass saved;
        try {
            // saveAndFlush, not save: a concurrent request can slip past the
            // nameProblem check above with the same trimmed name and still
            // be mid-flight when this one commits -- the DB's
            // classes_campaign_name_key unique index is the real guard, and
            // it only throws once the statement actually hits the database.
            // A plain save() can defer that INSERT/UPDATE past this method
            // returning (Hibernate batches writes to the next flush point),
            // so the exception would surface somewhere unrelated instead of
            // here as the 409 this race is supposed to produce.
            saved = characterClassRepository.saveAndFlush(characterClass);
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "a class named '" + characterClass.getName() + "' already exists in this campaign"));
        }
        return ResponseEntity.ok(toDto(saved, classSpellBudgetRepository.findByCharacterClass_Id(saved.getId())));
    }

    // Task 6: a global class copied into the campaign as homebrew, feature
    // tree and spell budgets included. The copy replaces its source (D8)
    // unless another class in this campaign already does -- V28's
    // classes_campaign_replaces_key allows only one per global class.
    // @Transactional: the class save and the budget saveAll are both or
    // neither.
    @Transactional
    public ResponseEntity<?> copyClass(Long campaignId, Long userId, Long classId, ClassCopyRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can create classes");
        }

        Optional<CharacterClass> source = characterClassRepository.findById(classId);
        if (source.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!source.get().isGlobal()) {
            return badRequest("only global classes can be copied");
        }
        String requested = request == null ? null : request.getName();
        String name = requested == null || requested.isBlank()
                ? ClassNames.homebrewName(source.get().getName(), n ->
                        characterClassRepository.findInCampaignByNormalizedName(campaignId, n).isPresent())
                : requested.trim();
        Optional<ResponseEntity<?>> problem = nameProblem(campaignId, name, null);
        if (problem.isPresent()) {
            return problem.get();
        }

        CharacterClass copy = classCopier.copy(source.get(), campaignId, name);
        if (characterClassRepository.findByCampaignIdAndReplacesClass_Id(campaignId, classId).isEmpty()) {
            copy.setReplacesClass(source.get());
        }
        CharacterClass saved = characterClassRepository.save(copy);
        List<ClassSpellBudget> budgets = classSpellBudgetRepository.saveAll(
                classSpellBudgetRepository.findByCharacterClass_Id(classId).stream()
                        .map(b -> new ClassSpellBudget(null, saved, b.getClassLevel(), b.getCantripsKnown(), b.getSpellsKnown()))
                        .toList());
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved, budgets));
    }

    // D8: the global class this homebrew class stands in for. targetId ==
    // null clears the link -- a real, reachable state (a fully custom
    // class), not "leave unchanged" like UpdateClassRequestDTO's fields.
    // This must run before save: V28's classes_campaign_replaces_key
    // partial unique index (campaign_id, replaces_class_id) would otherwise
    // let two campaign classes race to replace the same global class and
    // have the DB, not this 400, be what stops the second one.
    @Transactional
    public ResponseEntity<?> setReplaces(Long campaignId, Long userId, Long classId, ClassReplacesRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can update classes");
        }

        Optional<CharacterClass> found = findInCampaign(campaignId, classId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass homebrew = found.get();
        Long targetId = request == null ? null : request.getReplacesClassId();
        if (targetId == null) {
            homebrew.setReplacesClass(null);
        } else {
            Optional<CharacterClass> target = characterClassRepository.findById(targetId).filter(CharacterClass::isGlobal);
            if (target.isEmpty()) {
                return badRequest("replacesClassId must be a global class");
            }
            Optional<CharacterClass> existing = characterClassRepository.findByCampaignIdAndReplacesClass_Id(campaignId, targetId);
            if (existing.isPresent() && !existing.get().getId().equals(classId)) {
                return badRequest("'" + existing.get().getName() + "' already replaces " + target.get().getName()
                        + " in this campaign");
            }
            homebrew.setReplacesClass(target.get());
        }
        CharacterClass saved = characterClassRepository.save(homebrew);
        return ResponseEntity.ok(toDto(saved, classSpellBudgetRepository.findByCharacterClass_Id(classId)));
    }

    // @Transactional: this performs multiple writes on the success path
    // (deleteByCharacterClass_Id, then saveAll) -- both or neither. The
    // flush between them matters: class_spell_budgets has a unique
    // constraint on (class_id, class_level), and the incoming rows usually
    // reuse the same levels the deleted rows had (that's the whole point of
    // "replace the budgets"). Without a flush, the delete and the inserts
    // could be reordered by Hibernate and the insert would violate the
    // constraint against rows that hadn't actually been removed yet.
    @Transactional
    public ResponseEntity<?> setBudgets(Long campaignId, Long userId, Long classId, ClassSpellBudgetsRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can set spell budgets");
        }

        // Mutations only ever find the campaign's own classes (see
        // findInCampaign) -- a global class never matches, so this is a 404,
        // never a silent no-op or an edit of shared SRD data.
        Optional<CharacterClass> found = findInCampaign(campaignId, classId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (request == null || request.getRows() == null) {
            return badRequest("rows is required");
        }
        Set<Integer> levels = new HashSet<>();
        for (ClassSpellBudgetRowDTO row : request.getRows()) {
            if (row == null || row.getClassLevel() == null || row.getClassLevel() < 1 || row.getClassLevel() > 20
                    || !levels.add(row.getClassLevel())) {
                return badRequest("each row needs a unique classLevel from 1 to 20");
            }
            if ((row.getCantripsKnown() != null && row.getCantripsKnown() < 0)
                    || (row.getSpellsKnown() != null && row.getSpellsKnown() < 0)) {
                return badRequest("counts must be 0 or more");
            }
        }
        CharacterClass characterClass = found.get();
        classSpellBudgetRepository.deleteByCharacterClass_Id(classId);
        classSpellBudgetRepository.flush();
        List<ClassSpellBudget> saved = classSpellBudgetRepository.saveAll(request.getRows().stream()
                .map(r -> new ClassSpellBudget(null, characterClass, r.getClassLevel(), r.getCantripsKnown(), r.getSpellsKnown()))
                .toList());
        return ResponseEntity.ok(toDto(characterClass, saved));
    }

    // @Transactional: this now performs multiple writes on the success path
    // (deleteByCharacterClass_Id, then delete) -- both or neither.
    @Transactional
    public ResponseEntity<?> deleteClass(Long campaignId, Long userId, Long classId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can delete classes");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        // A class still attached to a SpellList can't be deleted without
        // violating the join table's FK -- 409 rather than silently editing
        // the DM's spell lists out from under them.
        if (spellListRepository.existsByClasses_Id(classOptional.get().getId())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "this class is still referenced by one or more spell lists; remove it from those lists first"));
        }
        // A class still assigned to a character's class entry can't be
        // deleted without violating that FK either (D6) -- 409 naming the
        // count rather than letting Postgres throw a 500.
        long users = characterClassEntryRepository.countByLinkedClass_Id(classId);
        if (users > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message",
                    users + (users == 1 ? " character class entry uses" : " character class entries use")
                            + " this class; assign them to another class first"));
        }
        // class_spell_budgets has no ON DELETE CASCADE for this class -- and
        // V28 gave renamed homebrew classes budget rows of their own -- so
        // those must go before the class row or the delete violates the FK.
        classSpellBudgetRepository.deleteByCharacterClass_Id(classId);
        // orphanRemoval=true on CharacterClass.features (and Feature.actions,
        // Action.damages) cascades this delete all the way down.
        characterClassRepository.delete(classOptional.get());
        return ResponseEntity.ok().build();
    }

    public ResponseEntity<?> addFeature(Long campaignId, Long userId, Long classId, FeatureRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can add features");
        }
        ResponseEntity<?> validation = validateFeatureRequest(request);
        if (validation != null) {
            return validation;
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();

        Feature feature = new Feature(null, characterClass, request.getLevel(), request.getDescription(),
                request.getMaxUses(), request.getRegainAt(), new ArrayList<>(), new ArrayList<>());
        feature.setName(request.getName().trim());
        Feature saved = featureRepository.save(feature);
        characterClass.getFeatures().add(saved);

        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(characterClass,
                classSpellBudgetRepository.findByCharacterClass_Id(characterClass.getId())));
    }

    public ResponseEntity<?> editFeature(Long campaignId, Long userId, Long classId, Long featureId, FeatureRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can edit features");
        }
        ResponseEntity<?> validation = validateFeatureRequest(request);
        if (validation != null) {
            return validation;
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Feature feature = featureOptional.get();
        feature.setLevel(request.getLevel());
        feature.setDescription(request.getDescription());
        feature.setName(request.getName().trim());
        feature.setMaxUses(request.getMaxUses());
        feature.setRegainAt(request.getRegainAt());
        featureRepository.save(feature);

        return ResponseEntity.ok(toDto(characterClass,
                classSpellBudgetRepository.findByCharacterClass_Id(characterClass.getId())));
    }

    public ResponseEntity<?> removeFeature(Long campaignId, Long userId, Long classId, Long featureId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can remove features");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        // orphanRemoval=true on CharacterClass.features deletes the row (and,
        // via Feature.actions' own orphanRemoval, every Action/Damage beneath
        // it) once it's removed from this collection and the class is saved.
        characterClass.getFeatures().remove(featureOptional.get());
        characterClassRepository.save(characterClass);

        return ResponseEntity.ok(toDto(characterClass,
                classSpellBudgetRepository.findByCharacterClass_Id(characterClass.getId())));
    }

    public ResponseEntity<?> addAction(Long campaignId, Long userId, Long classId, Long featureId, ActionRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can add actions");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();

        if (Boolean.TRUE.equals(request.getRequiresAttunement())) {
            return badRequest("requiresAttunement is only allowed on item actions");
        }
        ResponseEntity<?> fieldValidation = actionPassiveRules.validateActionRequest(request);
        if (fieldValidation != null) {
            return fieldValidation;
        }
        Object parentOrError = actionPassiveRules.resolveParent(request.getParentActionId(), null,
                candidate -> candidate.getFeature() != null && candidate.getFeature().getId().equals(feature.getId()), "feature");
        if (parentOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        Action parent = (Action) parentOrError;

        boolean isAttack = Boolean.TRUE.equals(request.getAttack());
        Action action = new Action(null, feature, request.getActionType(), isAttack, request.getDescription(), parent,
                request.getMainAbility(), request.getRange(), request.getDurationAmount(), request.getDurationUnit(), new ArrayList<>());
        action.setName(request.getName().trim());
        action.setAttackModifier(isAttack ? request.getAttackModifier() : null);
        if (isAttack) {
            action.setDamages(actionPassiveRules.buildDamages(request.getDamages(), action));
        }
        Action saved = actionRepository.save(action);
        feature.getActions().add(saved);

        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(characterClass,
                classSpellBudgetRepository.findByCharacterClass_Id(characterClass.getId())));
    }

    public ResponseEntity<?> editAction(Long campaignId, Long userId, Long classId, Long featureId, Long actionId, ActionRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can edit actions");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();
        Optional<Action> actionOptional = feature.getActions().stream().filter(a -> a.getId().equals(actionId)).findFirst();
        if (actionOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Action action = actionOptional.get();

        if (Boolean.TRUE.equals(request.getRequiresAttunement())) {
            return badRequest("requiresAttunement is only allowed on item actions");
        }
        ResponseEntity<?> fieldValidation = actionPassiveRules.validateActionRequest(request);
        if (fieldValidation != null) {
            return fieldValidation;
        }
        ResponseEntity<?> subActionValidation = actionPassiveRules.validateSubActionRules(actionId, request);
        if (subActionValidation != null) {
            return subActionValidation;
        }
        Object parentOrError = actionPassiveRules.resolveParent(request.getParentActionId(), actionId,
                candidate -> candidate.getFeature() != null && candidate.getFeature().getId().equals(feature.getId()), "feature");
        if (parentOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        Action parent = (Action) parentOrError;

        actionPassiveRules.applyActionEdit(action, request, parent);
        actionRepository.save(action);

        return ResponseEntity.ok(toDto(characterClass,
                classSpellBudgetRepository.findByCharacterClass_Id(characterClass.getId())));
    }

    public ResponseEntity<?> removeAction(Long campaignId, Long userId, Long classId, Long featureId, Long actionId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can remove actions");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();
        Optional<Action> actionOptional = feature.getActions().stream().filter(a -> a.getId().equals(actionId)).findFirst();
        if (actionOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        // orphanRemoval=true on Feature.actions (and Action.damages beneath
        // it) cascades this delete. Any Sub-Action pointing at this one as
        // its parentAction is left with parentAction=null (a plain @ManyToOne
        // FK, not a cascade-owning side) rather than being deleted itself --
        // deleting a "Top" container never silently deletes its children.
        // That reparenting-to-null must happen explicitly and be saved
        // *before* the parent is orphaned: leaving a child's in-memory
        // parentAction pointing at an about-to-be-deleted instance throws
        // TransientObjectException on flush instead of just working.
        Action toRemove = actionOptional.get();
        feature.getActions().stream()
                .filter(a -> a.getParentAction() != null && a.getParentAction().getId().equals(toRemove.getId()))
                .forEach(a -> a.setParentAction(null));
        feature.getActions().remove(toRemove);
        featureRepository.save(feature);

        return ResponseEntity.ok(toDto(characterClass,
                classSpellBudgetRepository.findByCharacterClass_Id(characterClass.getId())));
    }

    public ResponseEntity<?> addPassive(Long campaignId, Long userId, Long classId, Long featureId, PassiveRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can add passives");
        }
        if (Boolean.TRUE.equals(request.getRequiresAttunement())) {
            return badRequest("requiresAttunement is only allowed on item passives");
        }
        ResponseEntity<?> validation = actionPassiveRules.validatePassiveRequest(request);
        if (validation != null) {
            return validation;
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();

        Passive passive = new Passive(null, feature, request.getName(), request.getDescription(),
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        Passive saved = passiveRepository.save(passive);
        feature.getPassives().add(saved);

        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(characterClass,
                classSpellBudgetRepository.findByCharacterClass_Id(characterClass.getId())));
    }

    public ResponseEntity<?> editPassive(Long campaignId, Long userId, Long classId, Long featureId, Long passiveId, PassiveRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can edit passives");
        }
        if (Boolean.TRUE.equals(request.getRequiresAttunement())) {
            return badRequest("requiresAttunement is only allowed on item passives");
        }
        ResponseEntity<?> validation = actionPassiveRules.validatePassiveRequest(request);
        if (validation != null) {
            return validation;
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();
        Optional<Passive> passiveOptional = findPassiveInFeature(feature, passiveId);
        if (passiveOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Passive passive = passiveOptional.get();
        passive.setName(request.getName());
        passive.setDescription(request.getDescription());
        passiveRepository.save(passive);

        return ResponseEntity.ok(toDto(characterClass,
                classSpellBudgetRepository.findByCharacterClass_Id(characterClass.getId())));
    }

    public ResponseEntity<?> removePassive(Long campaignId, Long userId, Long classId, Long featureId, Long passiveId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can remove passives");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();
        Optional<Passive> passiveOptional = findPassiveInFeature(feature, passiveId);
        if (passiveOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        // orphanRemoval=true on Feature.passives (and each of Passive's three
        // Effect lists beneath it) cascades this delete all the way down.
        feature.getPassives().remove(passiveOptional.get());
        featureRepository.save(feature);

        return ResponseEntity.ok(toDto(characterClass,
                classSpellBudgetRepository.findByCharacterClass_Id(characterClass.getId())));
    }

    public ResponseEntity<?> addEffect(Long campaignId, Long userId, Long classId, Long featureId, Long passiveId, EffectRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can add effects");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();
        Optional<Passive> passiveOptional = findPassiveInFeature(feature, passiveId);
        if (passiveOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Passive passive = passiveOptional.get();

        ResponseEntity<?> error = actionPassiveRules.addEffect(passive, request, characterClass.getCampaignId());
        if (error != null) {
            return error;
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(characterClass,
                classSpellBudgetRepository.findByCharacterClass_Id(characterClass.getId())));
    }

    public ResponseEntity<?> editEffect(Long campaignId, Long userId, Long classId, Long featureId, Long passiveId,
                                         String effectTypeRaw, Long effectId, EffectRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can edit effects");
        }

        Object effectTypeOrError = actionPassiveRules.resolveEffectType(effectTypeRaw);
        if (effectTypeOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        EffectType effectType = (EffectType) effectTypeOrError;
        if (request.getEffectType() != effectType) {
            return badRequest("effectType in the URL must match effectType in the request body");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();
        Optional<Passive> passiveOptional = findPassiveInFeature(feature, passiveId);
        if (passiveOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Passive passive = passiveOptional.get();

        ResponseEntity<?> error = actionPassiveRules.editEffect(passive, effectType, effectId, request, characterClass.getCampaignId());
        if (error != null) {
            return error;
        }

        return ResponseEntity.ok(toDto(characterClass,
                classSpellBudgetRepository.findByCharacterClass_Id(characterClass.getId())));
    }

    public ResponseEntity<?> removeEffect(Long campaignId, Long userId, Long classId, Long featureId, Long passiveId,
                                           String effectTypeRaw, Long effectId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can remove effects");
        }

        Object effectTypeOrError = actionPassiveRules.resolveEffectType(effectTypeRaw);
        if (effectTypeOrError instanceof ResponseEntity<?> error) {
            return error;
        }
        EffectType effectType = (EffectType) effectTypeOrError;

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feature feature = featureOptional.get();
        Optional<Passive> passiveOptional = findPassiveInFeature(feature, passiveId);
        if (passiveOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Passive passive = passiveOptional.get();

        ResponseEntity<?> error = actionPassiveRules.removeEffect(passive, effectType, effectId);
        if (error != null) {
            return error;
        }
        passiveRepository.save(passive);

        return ResponseEntity.ok(toDto(characterClass,
                classSpellBudgetRepository.findByCharacterClass_Id(characterClass.getId())));
    }

    private Optional<Feature> findFeatureInClass(CharacterClass characterClass, Long featureId) {
        return characterClass.getFeatures().stream()
                .filter(f -> f.getId().equals(featureId))
                .findFirst();
    }

    private Optional<Passive> findPassiveInFeature(Feature feature, Long passiveId) {
        return feature.getPassives().stream()
                .filter(p -> p.getId().equals(passiveId))
                .findFirst();
    }

    private ResponseEntity<?> validateFeatureRequest(FeatureRequestDTO request) {
        if (request.getLevel() == null || request.getLevel() < 1) {
            return badRequest("level must be a positive integer");
        }
        if (request.getDescription() == null || request.getDescription().isBlank()) {
            return badRequest("description is required");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (request.getName().trim().length() > 120) {
            return badRequest("name must be at most 120 characters");
        }
        if (request.getMaxUses() != null && request.getRegainAt() == null) {
            return badRequest("regainAt is required when maxUses is set");
        }
        if (request.getMaxUses() == null && request.getRegainAt() != null) {
            return badRequest("maxUses is required when regainAt is set");
        }
        if (request.getMaxUses() != null && request.getMaxUses() < 1) {
            return badRequest("maxUses must be a positive integer");
        }
        return null;
    }

    // Mutations only ever find the campaign's own classes: a global class
    // (campaignId null) never matches, so every edit/delete/feature route
    // aimed at one is a 404, never a silent no-op. Null-safe on purpose --
    // c.getCampaignId() is null for a global class, and flipping the
    // comparison this way (rather than c.getCampaignId().equals(campaignId))
    // avoids an NPE for exactly that case.
    Optional<CharacterClass> findInCampaign(Long campaignId, Long classId) {
        return characterClassRepository.findById(classId)
                .filter(c -> campaignId.equals(c.getCampaignId()));
    }

    // Reads also see global classes.
    Optional<CharacterClass> findReadable(Long campaignId, Long classId) {
        return characterClassRepository.findById(classId)
                .filter(c -> c.isGlobal() || campaignId.equals(c.getCampaignId()));
    }

    // Empty when the name is usable for a class in this campaign (D1):
    // never a global (SRD) name, never a same-campaign duplicate other than
    // ownId itself (an update naming itself is not a clash). A global-name
    // clash is 400 with a homebrew suggestion; a same-campaign duplicate
    // stays the existing 409 contract.
    Optional<ResponseEntity<?>> nameProblem(Long campaignId, String name, Long ownId) {
        String normalized = ClassNames.normalize(name);
        Optional<CharacterClass> global = characterClassRepository.findGlobalByNormalizedName(normalized);
        if (global.isPresent()) {
            String suggestion = ClassNames.homebrewName(global.get().getName(), n ->
                    characterClassRepository.findInCampaignByNormalizedName(campaignId, n).isPresent());
            return Optional.of(badRequest("'" + name.trim() + "' is the name of an SRD class. Pick another name, e.g. '"
                    + suggestion + "'."));
        }
        Optional<CharacterClass> sameName = characterClassRepository.findInCampaignByNormalizedName(campaignId, normalized);
        if (sameName.isPresent() && !sameName.get().getId().equals(ownId)) {
            return Optional.of(ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "a class named '" + name.trim() + "' already exists in this campaign")));
        }
        return Optional.empty();
    }

    // Every budget row for a set of classes, in one query rather than one
    // per class -- listClasses maps a whole campaign's worth at once.
    private Map<Long, List<ClassSpellBudget>> budgetsByClass(List<CharacterClass> classes) {
        List<Long> ids = classes.stream().map(CharacterClass::getId).toList();
        return classSpellBudgetRepository.findByCharacterClass_IdIn(ids).stream()
                .collect(Collectors.groupingBy(b -> b.getCharacterClass().getId()));
    }

    ClassDTO toDto(CharacterClass entity, List<ClassSpellBudget> budgets) {
        List<FeatureDTO> features = entity.getFeatures() == null ? List.of() : entity.getFeatures().stream()
                .map(this::toDto)
                .toList();
        ClassDTO dto = new ClassDTO(entity.getId(), entity.getCampaignId(), entity.getName(), features);
        // Passed through as-is, including null -- null means the DM never
        // set it, and CasterProgressionResolver (not this mapping) is what
        // treats that as NONE. Coercing it here would throw away the
        // "never set" vs "explicitly NONE" distinction before it ever
        // reaches a caller.
        dto.setCasterProgression(entity.getCasterProgression());
        dto.setHitDie(entity.getHitDie());
        dto.setMainAbilities(new ArrayList<>(entity.getMainAbilities()));
        dto.setReplacesClassId(entity.getReplacesClass() == null ? null : entity.getReplacesClass().getId());
        dto.setBudgets(budgets.stream()
                .sorted(Comparator.comparingInt(ClassSpellBudget::getClassLevel))
                .map(b -> new ClassSpellBudgetRowDTO(b.getClassLevel(), b.getCantripsKnown(), b.getSpellsKnown()))
                .toList());
        return dto;
    }

    FeatureDTO toDto(Feature entity) {
        List<ActionDTO> actions = entity.getActions() == null ? List.of() : entity.getActions().stream()
                .map(AbilityDtoMapper::toDto)
                .toList();
        List<PassiveDTO> passives = entity.getPassives() == null ? List.of() : entity.getPassives().stream()
                .map(AbilityDtoMapper::toDto)
                .toList();
        FeatureDTO dto = new FeatureDTO(entity.getId(), entity.getLevel(), entity.getDescription(),
                entity.getMaxUses(), entity.getRegainAt(), actions, passives);
        dto.setName(entity.getName());
        return dto;
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private ResponseEntity<?> forbidden(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", message));
    }
}
