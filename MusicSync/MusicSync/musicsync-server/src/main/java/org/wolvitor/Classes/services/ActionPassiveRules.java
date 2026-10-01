package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.ConditionEffect;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.entities.DamageScalingRow;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.ProficiencyEffect;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.ConditionEffectRepository;
import org.wolvitor.Classes.repos.ModificationEffectRepository;
import org.wolvitor.Classes.repos.ProficiencyEffectRepository;
import org.wolvitor.Classes.repos.SpellEffectRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.ConditionEffectRequestDTO;
import org.wolvitor.dtos.Classes.DamageRequestDTO;
import org.wolvitor.dtos.Classes.DamageScalingRowDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.ModificationEffectRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.dtos.Classes.ProficiencyEffectRequestDTO;
import org.wolvitor.dtos.Classes.SpellEffectRequestDTO;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.EffectType;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

// Action/Passive/Effect rules shared by class Features and catalog items
// (MUSYNC-221). Moved unchanged from ClassManagementService; the owner-
// specific parts (finding the owner, permissions, attaching the new row to
// the owner) stay with the calling service. Methods return null when the
// input is valid, or the ResponseEntity to send; resolveParent and
// resolveEffectType return either the result or a ResponseEntity -- the
// same Object-return convention the class service used.
@Component
@RequiredArgsConstructor
public class ActionPassiveRules {

    private final ActionRepository actionRepository;
    private final ModificationEffectRepository modificationEffectRepository;
    private final ConditionEffectRepository conditionEffectRepository;
    private final SpellEffectRepository spellEffectRepository;
    private final SkillDefinitionRepository skillDefinitionRepository;
    private final SpellRepository spellRepository;
    private final ProficiencyEffectRepository proficiencyEffectRepository;

    // --- Actions ---

    public ResponseEntity<?> validateActionRequest(ActionRequestDTO request) {
        if (request.getActionType() == null) {
            return badRequest("actionType is required");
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
        boolean isAttack = Boolean.TRUE.equals(request.getAttack());
        if (isAttack) {
            if (request.getMainAbility() == null) {
                return badRequest("mainAbility is required when isAttack is true");
            }
            if (request.getRange() == null || request.getRange() < 0) {
                return badRequest("range is required when isAttack is true");
            }
            if (request.getDurationAmount() == null || request.getDurationAmount() < 1) {
                return badRequest("durationAmount is required when isAttack is true");
            }
            if (request.getDurationUnit() == null) {
                return badRequest("durationUnit is required when isAttack is true");
            }
            List<DamageRequestDTO> damages = request.getDamages() == null ? List.of() : request.getDamages();
            if (damages.size() > 2) {
                return badRequest("an action can have at most two Damages");
            }
            for (DamageRequestDTO damage : damages) {
                if (damage.getDie() == null) {
                    return badRequest("die is required for every Damage");
                }
                if (damage.getAmount() == null || damage.getAmount() < 0) {
                    return badRequest("amount is required for every Damage");
                }
                if (damage.getDamageType() == null) {
                    return badRequest("damageType is required for every Damage");
                }
                // Seeding spec D7: per-class-level scaling steps (Task 6).
                // Carried forward like SpellUpcastRow -- levels 2-20 only
                // (level 1 IS the base damage above), strictly increasing,
                // and each row must actually change something.
                List<DamageScalingRowDTO> rows = damage.getScalingRows() == null ? List.of() : damage.getScalingRows();
                Integer previousLevel = null;
                for (DamageScalingRowDTO row : rows) {
                    if (row == null || row.getClassLevel() == null) {
                        return badRequest("every scaling row needs a classLevel");
                    }
                    if (row.getClassLevel() == 1) {
                        return badRequest("scaling rows start at class level 2 (level 1 is the base damage)");
                    }
                    if (row.getClassLevel() < 2 || row.getClassLevel() > 20) {
                        return badRequest("scaling row levels must be between 2 and 20");
                    }
                    if (row.getAmount() == null && row.getDie() == null && row.getFlatDamage() == null) {
                        return badRequest("a scaling row must change amount, die or flatDamage");
                    }
                    if (previousLevel != null && row.getClassLevel() <= previousLevel) {
                        return badRequest("scaling row levels must be strictly increasing");
                    }
                    previousLevel = row.getClassLevel();
                }
            }
        } else {
            if (request.getMainAbility() != null || request.getRange() != null
                    || request.getDurationAmount() != null || request.getDurationUnit() != null
                    || (request.getDamages() != null && !request.getDamages().isEmpty())
                    || request.getAttackModifier() != null) {
                return badRequest("attack-only fields (mainAbility, range, duration, damages, attackModifier) must be omitted when isAttack is false");
            }
        }
        return null;
    }

    // Edit-only rules about an action that already has sub-actions.
    public ResponseEntity<?> validateSubActionRules(Long actionId, ActionRequestDTO request) {
        boolean isAttack = Boolean.TRUE.equals(request.getAttack());
        boolean hasChildren = actionRepository.existsByParentAction_Id(actionId);
        if (isAttack && hasChildren) {
            return badRequest("an action with existing sub-actions cannot be marked as an attack");
        }
        // An action that already has its own children can't become someone
        // else's child either -- that would create a 2-level-deep chain,
        // violating "max 1 level deep" just as surely as chaining the other
        // direction (checked in resolveParent via the *candidate parent's*
        // own parentAction).
        if (request.getParentActionId() != null && hasChildren) {
            return badRequest("an action with existing sub-actions cannot itself become a sub-action");
        }
        return null;
    }

    // Returns either the resolved parent Action (possibly null, meaning "no
    // parent") or a ResponseEntity error to return as-is. excludeActionId is
    // the action currently being edited (null when adding), so it can't be
    // set as its own parent. sameOwner tests whether the found parent
    // belongs to the same owner (Feature or CatalogItem) as the caller.
    public Object resolveParent(Long parentActionId, Long excludeActionId, Predicate<Action> sameOwner, String ownerLabel) {
        if (parentActionId == null) {
            return null;
        }
        if (parentActionId.equals(excludeActionId)) {
            return badRequest("an action cannot be its own parent");
        }
        Optional<Action> parentOptional = actionRepository.findById(parentActionId);
        if (parentOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Action parent = parentOptional.get();
        if (!sameOwner.test(parent)) {
            return badRequest("parentAction must belong to the same " + ownerLabel);
        }
        if (parent.getParentAction() != null) {
            return badRequest("parentAction cannot itself be a sub-action (max 1 level deep)");
        }
        if (parent.isAttack()) {
            return badRequest("parentAction cannot be an attack action");
        }
        return parent;
    }

    // ADD path: no existing damages to carry rows over from, so a null
    // scalingRows simply produces none -- same as always.
    public List<Damage> buildDamages(List<DamageRequestDTO> requests, Action owner) {
        return buildDamages(requests, owner, List.of());
    }

    // EDIT path (I3): a null scalingRows on a request row means UNCHANGED,
    // not "clear" -- the matched EXISTING damage's rows (by list position,
    // the same way damages are already correlated between request and
    // entity here) are carried over onto the freshly-built replacement
    // Damage. An explicit [] still clears them, same as always.
    public List<Damage> buildDamages(List<DamageRequestDTO> requests, Action owner, List<Damage> existingDamages) {
        if (requests == null) {
            return new ArrayList<>();
        }
        List<Damage> damages = new ArrayList<>();
        for (int i = 0; i < requests.size(); i++) {
            DamageRequestDTO request = requests.get(i);
            Damage damage = new Damage(null, owner, request.getDie(), request.getAmount(), request.getBaseDamage(), request.getDamageType());
            // Bonus-damage passthrough (Task 6): same defaulting as
            // SpellManagementService.addDamages, so a FLAT-only weapon
            // Damage keeps behaving exactly as before.
            damage.setValueSource(request.getValueSource() == null ? ValueSource.FLAT : request.getValueSource());
            damage.setAbilityRef(request.getAbilityRef());
            damage.setCastQuantity(request.getCastQuantity() == null ? 1 : request.getCastQuantity());
            if (request.getScalingRows() == null) {
                Damage existing = i < existingDamages.size() ? existingDamages.get(i) : null;
                if (existing != null) {
                    for (DamageScalingRow row : existing.getScalingRows()) {
                        damage.getScalingRows().add(new DamageScalingRow(null, damage, row.getClassLevel(),
                                row.getAmount(), row.getDie(), row.getFlatDamage()));
                    }
                }
            } else {
                for (DamageScalingRowDTO row : request.getScalingRows()) {
                    damage.getScalingRows().add(new DamageScalingRow(null, damage, row.getClassLevel(), row.getAmount(), row.getDie(), row.getFlatDamage()));
                }
            }
            damages.add(damage);
        }
        return damages;
    }

    // The field updates of editAction (actionType, attack, description,
    // parentAction, attack-only fields cleared for non-attacks, damages
    // replaced), without the save.
    public void applyActionEdit(Action action, ActionRequestDTO request, Action parent) {
        boolean isAttack = Boolean.TRUE.equals(request.getAttack());
        action.setActionType(request.getActionType());
        action.setAttack(isAttack);
        action.setDescription(request.getDescription());
        action.setName(request.getName().trim());
        action.setParentAction(parent);
        action.setMainAbility(isAttack ? request.getMainAbility() : null);
        action.setAttackModifier(isAttack ? request.getAttackModifier() : null);
        action.setRange(isAttack ? request.getRange() : null);
        action.setDurationAmount(isAttack ? request.getDurationAmount() : null);
        action.setDurationUnit(isAttack ? request.getDurationUnit() : null);
        // Captured before clearing: buildDamages' edit overload matches
        // these against the request's damage rows by list position to
        // carry a null scalingRows' rows across (I3).
        List<Damage> previousDamages = new ArrayList<>(action.getDamages());
        action.getDamages().clear();
        if (isAttack) {
            action.getDamages().addAll(buildDamages(request.getDamages(), action, previousDamages));
        }
        // I3 (controller ruling): null useCost on an EDIT means UNCHANGED,
        // not "reset to 1" -- only the ADD path (FeatureTreeOperations.
        // addAction) defaults a null to 1, since there is no existing value
        // to preserve there. Item actions' useCost is validated null before
        // reaching this point (ItemAbilityService), so they are never
        // affected either way.
        if (request.getUseCost() != null) {
            action.setUseCost(request.getUseCost());
        }
    }

    // --- Passives ---

    public ResponseEntity<?> validatePassiveRequest(PassiveRequestDTO request) {
        if (request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (request.getDescription() == null || request.getDescription().isBlank()) {
            return badRequest("description is required");
        }
        if (request.getEffects() != null && !request.getEffects().isEmpty()) {
            return badRequest("effects must be managed through the /effects routes, not embedded in the Passive body");
        }
        return null;
    }

    private ResponseEntity<?> validateModificationEffectRequest(ModificationEffectRequestDTO request) {
        if (request.getTargetType() == null) {
            return badRequest("targetType is required");
        }
        int slotsSet = countNonNull(request.getAdjustableValue(), request.getSkillDefinitionId(),
                request.getSavingThrowAbility(), request.getSpeedType(), request.getSenseType());
        if (slotsSet != 1) {
            return badRequest("exactly one of adjustableValue, skillDefinitionId, savingThrowAbility, speedType, senseType must be set");
        }
        boolean slotMatchesTarget = switch (request.getTargetType()) {
            case ADJUSTABLE_VALUE -> request.getAdjustableValue() != null;
            case SKILL -> request.getSkillDefinitionId() != null;
            case SAVING_THROW -> request.getSavingThrowAbility() != null;
            case SPEED -> request.getSpeedType() != null;
            case SENSE -> request.getSenseType() != null;
        };
        if (!slotMatchesTarget) {
            return badRequest("the set target-slot field must match targetType");
        }
        if (request.getType() == null) {
            return badRequest("type is required");
        }
        if (request.getValueSource() == null) {
            return badRequest("valueSource is required");
        }
        switch (request.getValueSource()) {
            case FLAT -> {
                if (request.getFlatValue() == null) {
                    return badRequest("flatValue is required when valueSource is FLAT");
                }
                if (request.getSourceAbility() != null) {
                    return badRequest("sourceAbility must be omitted when valueSource is FLAT");
                }
            }
            case ABILITY_MODIFIER -> {
                if (request.getSourceAbility() == null) {
                    return badRequest("sourceAbility is required when valueSource is ABILITY_MODIFIER");
                }
                if (request.getFlatValue() != null) {
                    return badRequest("flatValue must be omitted when valueSource is ABILITY_MODIFIER");
                }
            }
            case PROFICIENCY_BONUS -> {
                if (request.getFlatValue() != null || request.getSourceAbility() != null) {
                    return badRequest("flatValue and sourceAbility must be omitted when valueSource is PROFICIENCY_BONUS");
                }
                // A3: the value would read the slot it is changing.
                if (request.getTargetType() == ModificationTargetType.ADJUSTABLE_VALUE
                        && request.getAdjustableValue() == AdjustableValue.PROFICIENCY_BONUS) {
                    return badRequest("a PROFICIENCY_BONUS modification can't use PROFICIENCY_BONUS as its value");
                }
            }
            case LEVEL -> {
                if (request.getFlatValue() != null || request.getSourceAbility() != null) {
                    return badRequest("flatValue and sourceAbility must be omitted when valueSource is LEVEL");
                }
            }
        }
        if (request.getLabel() == null || request.getLabel().isBlank()) {
            return badRequest("label is required");
        }
        return null;
    }

    private static int countNonNull(Object... values) {
        int count = 0;
        for (Object value : values) {
            if (value != null) {
                count++;
            }
        }
        return count;
    }

    // Validates and builds a ModificationEffect from a request, resolving
    // its skillDefinition FK when targetType == SKILL. Returns either the
    // built (unsaved) entity or a ResponseEntity error -- same Object-return
    // convention as resolveParent.
    private Object buildModificationEffect(ModificationEffectRequestDTO request, Passive passive) {
        ResponseEntity<?> validation = validateModificationEffectRequest(request);
        if (validation != null) {
            return validation;
        }
        ModificationEffect effect = new ModificationEffect();
        effect.setPassive(passive);
        effect.setTargetType(request.getTargetType());
        effect.setAdjustableValue(request.getAdjustableValue());
        effect.setSavingThrowAbility(request.getSavingThrowAbility());
        effect.setSpeedType(request.getSpeedType());
        effect.setSenseType(request.getSenseType());
        effect.setType(request.getType());
        effect.setValueSource(request.getValueSource());
        effect.setFlatValue(request.getFlatValue());
        effect.setSourceAbility(request.getSourceAbility());
        effect.setLabel(request.getLabel());
        if (request.getTargetType() == ModificationTargetType.SKILL) {
            Optional<SkillDefinition> skillOptional = skillDefinitionRepository.findById(request.getSkillDefinitionId());
            if (skillOptional.isEmpty()) {
                return badRequest("skillDefinitionId does not exist");
            }
            effect.setSkillDefinition(skillOptional.get());
        }
        return effect;
    }

    private ResponseEntity<?> validateConditionEffectRequest(ConditionEffectRequestDTO request) {
        if (request.getCondition() == null) {
            return badRequest("condition is required");
        }
        if (request.getMode() == null) {
            return badRequest("mode is required");
        }
        return null;
    }

    // Validates a SpellEffect request (existence, campaign accessibility,
    // and the LIMITED/PERMANENT field rules) and resolves the referenced
    // Spell. Returns either the resolved Spell or a ResponseEntity error.
    // The accessibility predicate is identical to
    // SpellListManagementService.setSpells's: a spell is usable if it's
    // global (campaignId == null) or belongs to this same campaign.
    private Object resolveSpellEffectSpell(SpellEffectRequestDTO request, Long campaignId) {
        if (request.getSpellId() == null) {
            return badRequest("spellId is required");
        }
        Optional<Spell> spellOptional = spellRepository.findById(request.getSpellId());
        if (spellOptional.isEmpty()) {
            return badRequest("spellId does not exist");
        }
        Spell spell = spellOptional.get();
        boolean accessible = spell.getCampaignId() == null || campaignId.equals(spell.getCampaignId());
        if (!accessible) {
            return badRequest("spellId is not accessible in this campaign");
        }
        if (request.getAccessType() == null) {
            return badRequest("accessType is required");
        }
        if (request.getAccessType() == SpellAccessType.LIMITED) {
            if (request.getMaxUses() == null || request.getMaxUses() < 1) {
                return badRequest("maxUses is required when accessType is LIMITED");
            }
            if (request.getRegainAt() == null) {
                return badRequest("regainAt is required when accessType is LIMITED");
            }
            if (request.getUseCost() != null && request.getUseCost() < 1) {
                return badRequest("useCost must be a positive integer");
            }
        } else {
            // Reworded (Task 5) to cover every non-LIMITED accessType, not
            // just PERMANENT -- ALWAYS_PREPARED and EXPANDED_LIST (Task 7)
            // hit this branch too.
            if (request.getMaxUses() != null || request.getRegainAt() != null || request.getUseCost() != null) {
                return badRequest("maxUses, regainAt and useCost must be omitted when accessType is " + request.getAccessType());
            }
        }
        return spell;
    }

    // --- Effects ---

    public Object resolveEffectType(String raw) {
        try {
            return EffectType.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return badRequest("effectType must be one of MODIFICATION, CONDITION, SPELL, PROFICIENCY");
        }
    }

    // The per-type bodies of addEffect after the passive was found.
    // campaignId = the owner's campaign (spell accessibility). null =
    // success; the caller builds its own success response.
    public ResponseEntity<?> addEffect(Passive passive, EffectRequestDTO request, Long campaignId) {
        if (request instanceof ModificationEffectRequestDTO modRequest) {
            Object effectOrError = buildModificationEffect(modRequest, passive);
            if (effectOrError instanceof ResponseEntity<?> error) {
                return error;
            }
            ModificationEffect saved = modificationEffectRepository.save((ModificationEffect) effectOrError);
            passive.getModificationEffects().add(saved);
        } else if (request instanceof ConditionEffectRequestDTO condRequest) {
            ResponseEntity<?> validation = validateConditionEffectRequest(condRequest);
            if (validation != null) {
                return validation;
            }
            ConditionEffect effect = new ConditionEffect();
            effect.setPassive(passive);
            effect.setCondition(condRequest.getCondition());
            effect.setMode(condRequest.getMode());
            ConditionEffect saved = conditionEffectRepository.save(effect);
            passive.getConditionEffects().add(saved);
        } else if (request instanceof SpellEffectRequestDTO spellRequest) {
            Object spellOrError = resolveSpellEffectSpell(spellRequest, campaignId);
            if (spellOrError instanceof ResponseEntity<?> error) {
                return error;
            }
            SpellEffect effect = new SpellEffect();
            effect.setPassive(passive);
            effect.setSpell((Spell) spellOrError);
            effect.setAccessType(spellRequest.getAccessType());
            effect.setMaxUses(spellRequest.getMaxUses());
            effect.setRegainAt(spellRequest.getRegainAt());
            effect.setUseCost(spellRequest.getUseCost() == null ? 1 : spellRequest.getUseCost());
            SpellEffect saved = spellEffectRepository.save(effect);
            passive.getSpellEffects().add(saved);
        } else if (request instanceof ProficiencyEffectRequestDTO profRequest) {
            ResponseEntity<?> validation = validateProficiencyEffectRequest(profRequest, passive);
            if (validation != null) {
                return validation;
            }
            ProficiencyEffect effect = new ProficiencyEffect();
            effect.setPassive(passive);
            Object builtOrError = buildProficiencyEffect(profRequest, effect);
            if (builtOrError instanceof ResponseEntity<?> error) {
                return error;
            }
            ProficiencyEffect saved = proficiencyEffectRepository.save(effect);
            passive.getProficiencyEffects().add(saved);
        } else {
            return badRequest("effectType is required");
        }
        return null;
    }

    // The per-type body of editEffect after the passive was found and the
    // effectType was resolved/matched. campaignId = the owner's campaign
    // (spell accessibility). null = success.
    public ResponseEntity<?> editEffect(Passive passive, EffectType effectType, Long effectId,
                                         EffectRequestDTO request, Long campaignId) {
        switch (effectType) {
            case MODIFICATION -> {
                Optional<ModificationEffect> existingOptional = passive.getModificationEffects().stream()
                        .filter(e -> e.getId().equals(effectId)).findFirst();
                if (existingOptional.isEmpty()) {
                    return ResponseEntity.notFound().build();
                }
                Object effectOrError = buildModificationEffect((ModificationEffectRequestDTO) request, passive);
                if (effectOrError instanceof ResponseEntity<?> error) {
                    return error;
                }
                ModificationEffect updated = (ModificationEffect) effectOrError;
                ModificationEffect existing = existingOptional.get();
                existing.setTargetType(updated.getTargetType());
                existing.setAdjustableValue(updated.getAdjustableValue());
                existing.setSkillDefinition(updated.getSkillDefinition());
                existing.setSavingThrowAbility(updated.getSavingThrowAbility());
                existing.setSpeedType(updated.getSpeedType());
                existing.setSenseType(updated.getSenseType());
                existing.setType(updated.getType());
                existing.setValueSource(updated.getValueSource());
                existing.setFlatValue(updated.getFlatValue());
                existing.setSourceAbility(updated.getSourceAbility());
                existing.setLabel(updated.getLabel());
                modificationEffectRepository.save(existing);
            }
            case CONDITION -> {
                Optional<ConditionEffect> existingOptional = passive.getConditionEffects().stream()
                        .filter(e -> e.getId().equals(effectId)).findFirst();
                if (existingOptional.isEmpty()) {
                    return ResponseEntity.notFound().build();
                }
                ConditionEffectRequestDTO condRequest = (ConditionEffectRequestDTO) request;
                ResponseEntity<?> validation = validateConditionEffectRequest(condRequest);
                if (validation != null) {
                    return validation;
                }
                ConditionEffect existing = existingOptional.get();
                existing.setCondition(condRequest.getCondition());
                existing.setMode(condRequest.getMode());
                conditionEffectRepository.save(existing);
            }
            case SPELL -> {
                Optional<SpellEffect> existingOptional = passive.getSpellEffects().stream()
                        .filter(e -> e.getId().equals(effectId)).findFirst();
                if (existingOptional.isEmpty()) {
                    return ResponseEntity.notFound().build();
                }
                SpellEffectRequestDTO spellRequest = (SpellEffectRequestDTO) request;
                Object spellOrError = resolveSpellEffectSpell(spellRequest, campaignId);
                if (spellOrError instanceof ResponseEntity<?> error) {
                    return error;
                }
                SpellEffect existing = existingOptional.get();
                existing.setSpell((Spell) spellOrError);
                existing.setAccessType(spellRequest.getAccessType());
                existing.setMaxUses(spellRequest.getMaxUses());
                existing.setRegainAt(spellRequest.getRegainAt());
                // I3: null useCost on an EDIT means UNCHANGED, same rule as
                // applyActionEdit above -- only addEffect's ADD path
                // defaults a null to 1.
                if (spellRequest.getUseCost() != null) {
                    existing.setUseCost(spellRequest.getUseCost());
                }
                spellEffectRepository.save(existing);
            }
            case PROFICIENCY -> {
                Optional<ProficiencyEffect> existingOptional = passive.getProficiencyEffects().stream()
                        .filter(e -> e.getId().equals(effectId)).findFirst();
                if (existingOptional.isEmpty()) {
                    return ResponseEntity.notFound().build();
                }
                ProficiencyEffectRequestDTO profRequest = (ProficiencyEffectRequestDTO) request;
                ResponseEntity<?> validation = validateProficiencyEffectRequest(profRequest, passive);
                if (validation != null) {
                    return validation;
                }
                ProficiencyEffect existing = existingOptional.get();
                Object builtOrError = buildProficiencyEffect(profRequest, existing);
                if (builtOrError instanceof ResponseEntity<?> error) {
                    return error;
                }
                proficiencyEffectRepository.save(existing);
            }
        }
        return null;
    }

    // The per-type body of removeEffect after the passive was found and the
    // effectType was resolved. Only removes the effect from the passive's
    // list -- the caller saves the passive. null = success.
    public ResponseEntity<?> removeEffect(Passive passive, EffectType effectType, Long effectId) {
        switch (effectType) {
            case MODIFICATION -> {
                Optional<ModificationEffect> existingOptional = passive.getModificationEffects().stream()
                        .filter(e -> e.getId().equals(effectId)).findFirst();
                if (existingOptional.isEmpty()) {
                    return ResponseEntity.notFound().build();
                }
                passive.getModificationEffects().remove(existingOptional.get());
            }
            case CONDITION -> {
                Optional<ConditionEffect> existingOptional = passive.getConditionEffects().stream()
                        .filter(e -> e.getId().equals(effectId)).findFirst();
                if (existingOptional.isEmpty()) {
                    return ResponseEntity.notFound().build();
                }
                passive.getConditionEffects().remove(existingOptional.get());
            }
            case SPELL -> {
                Optional<SpellEffect> existingOptional = passive.getSpellEffects().stream()
                        .filter(e -> e.getId().equals(effectId)).findFirst();
                if (existingOptional.isEmpty()) {
                    return ResponseEntity.notFound().build();
                }
                passive.getSpellEffects().remove(existingOptional.get());
            }
            case PROFICIENCY -> {
                Optional<ProficiencyEffect> existingOptional = passive.getProficiencyEffects().stream()
                        .filter(e -> e.getId().equals(effectId)).findFirst();
                if (existingOptional.isEmpty()) {
                    return ResponseEntity.notFound().build();
                }
                passive.getProficiencyEffects().remove(existingOptional.get());
            }
        }
        return null;
    }

    // D10 / A10 / A11. Owner rules come from the passive itself: an item
    // passive can't hold a grant, and firstClassOnly needs a class root.
    private ResponseEntity<?> validateProficiencyEffectRequest(ProficiencyEffectRequestDTO request, Passive passive) {
        if (passive.getFeature() == null) {
            return badRequest("proficiency effects are only allowed on feature passives");
        }
        if (request.getCategory() == null) {
            return badRequest("category is required");
        }
        if (request.getCategory() == ProficiencyCategory.SKILL) {
            if (request.getValue() != null) {
                return badRequest("a SKILL grant takes skillDefinitionId, not value");
            }
            if (request.getSkillDefinitionId() == null) {
                return badRequest("skillDefinitionId is required for a SKILL grant");
            }
            if (request.getLevel() != null && request.getLevel() != ProficencyLevel.FULL
                    && request.getLevel() != ProficencyLevel.EXPERTISE) {
                return badRequest("level must be FULL or EXPERTISE");
            }
        } else {
            if (request.getSkillDefinitionId() != null) {
                return badRequest("skillDefinitionId is only allowed on a SKILL grant");
            }
            if (request.getLevel() != null) {
                return badRequest("level is only allowed on a SKILL grant");
            }
            if (!FeatPrerequisites.isProficiency(request.getCategory(), request.getValue())) {
                return badRequest("value must be a " + request.getCategory() + " constant");
            }
        }
        if (Boolean.TRUE.equals(request.getFirstClassOnly())
                && !(passive.getFeature().root() instanceof CharacterClass)) {
            return badRequest("firstClassOnly is only allowed on class features");
        }
        return null;
    }

    // Fills target from a validated request; returns target, or a
    // ResponseEntity error when the skill doesn't exist.
    private Object buildProficiencyEffect(ProficiencyEffectRequestDTO request, ProficiencyEffect target) {
        SkillDefinition skill = null;
        if (request.getCategory() == ProficiencyCategory.SKILL) {
            skill = skillDefinitionRepository.findById(request.getSkillDefinitionId()).orElse(null);
            if (skill == null) {
                return badRequest("skillDefinitionId does not exist");
            }
        }
        // null level = unchanged on edit: keep the stored level while the grant
        // stays a SKILL grant; default to FULL on add or when switching to SKILL.
        ProficencyLevel keptLevel = target.getCategory() == ProficiencyCategory.SKILL ? target.getLevel() : null;
        target.setCategory(request.getCategory());
        target.setValue(request.getCategory() == ProficiencyCategory.SKILL ? null : request.getValue());
        target.setSkillDefinition(skill);
        target.setLevel(request.getCategory() != ProficiencyCategory.SKILL ? null
                : request.getLevel() != null ? request.getLevel()
                : keptLevel != null ? keptLevel : ProficencyLevel.FULL);
        if (request.getFirstClassOnly() != null) {
            target.setFirstClassOnly(request.getFirstClassOnly());
        }
        return target;
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
