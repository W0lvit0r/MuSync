package org.wolvitor.Classes.services;

import org.springframework.stereotype.Component;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.ConditionEffect;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.entities.DamageScalingRow;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.FeatureSelectionValue;
import org.wolvitor.Classes.entities.FeatureUseRow;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.ProficiencyEffect;
import org.wolvitor.Classes.entities.SpellEffect;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

// Deep copy of a class's feature tree for "copy a global class into the
// campaign" (class-model-merge Task 6). Returns an unsaved tree: every id is
// null and every owner points at its new parent, so saving the class
// cascades the whole copy. Class-tree rows are never shared between the
// original and the copy; only the catalogue rows they point at are
// (SpellEffect.spell, ModificationEffect.skillDefinition). The item owner
// (catalogItem) and Damage.spell stay null -- each copied row has exactly
// one owner, its new parent, as the DB's owner checks require.
//
// ClassCopierTest compares original and copy field by field, so a field
// added to one of these entities fails that test until it is copied here.
@Component
public class ClassCopier {

    public CharacterClass copy(CharacterClass source, Long campaignId, String name) {
        CharacterClass copy = new CharacterClass(null, campaignId, name, new ArrayList<>());
        copy.setHitDie(source.getHitDie());
        copy.setMainAbilities(new ArrayList<>(source.getMainAbilities()));
        copy.setCasterProgression(source.getCasterProgression());
        copy.setSavingThrowProficiencies(new ArrayList<>(source.getSavingThrowProficiencies()));
        copy.setSpellcastingAbility(source.getSpellcastingAbility());
        // sourceKey stays null (a copy is homebrew, not a seed row);
        // replacesClass is the caller's decision.
        for (Feature feature : nullSafe(source.getFeatures())) {
            Feature f = copyFeature(feature);
            f.setCharacterClass(copy);
            copy.getFeatures().add(f);
        }
        return copy;
    }

    // Sets no owner: the caller makes the copy a top-level feature of the
    // copied class, or (for an OPTION) the option of the copied CHOICE.
    private Feature copyFeature(Feature source) {
        Feature copy = new Feature();
        copy.setName(source.getName());
        copy.setLevel(source.getLevel());
        copy.setDescription(source.getDescription());
        copy.setUsesSource(source.getUsesSource());
        copy.setUsesFlat(source.getUsesFlat());
        copy.setUsesAbility(source.getUsesAbility());
        copy.setUsesPerLevelMultiplier(source.getUsesPerLevelMultiplier());
        copy.setUseRows(copyAll(source.getUseRows(), r -> new FeatureUseRow(null, copy, r.getLevel(), r.getMaxUses())));
        copy.setProficiencyCategory(source.getProficiencyCategory());
        // B2 choice properties; the allowed list is rebuilt as new rows owned
        // by the copy (the skills they point at are catalogue rows, shared).
        copy.setProficiencyLevel(source.getProficiencyLevel());
        copy.setClassScope(source.getClassScope());
        copy.setRequiresProficiency(source.isRequiresProficiency());
        copy.setSecondProficiencyCategory(source.getSecondProficiencyCategory());
        copy.setGrantsSavingThrow(source.isGrantsSavingThrow());
        copy.setRitualOnly(source.isRitualOnly());
        copy.setAttackRollOnly(source.isAttackRollOnly());
        copy.setSpellAccess(source.getSpellAccess());
        copy.setSpellUses(source.getSpellUses());
        copy.setSpellRegainAt(source.getSpellRegainAt());
        copy.setAllowedValues(copyAll(source.getAllowedValues(), v -> v.getSkillDefinition() != null
                ? FeatureSelectionValue.skill(copy, v.getSkillDefinition())
                : FeatureSelectionValue.value(copy, v.getProficiencyValue())));
        // sourceKey stays null: a copy is homebrew, not the seeded global (D13).
        copy.setRegainAt(source.getRegainAt());

        // Two passes: copy every action first, then re-point each copied
        // sub-action's parentAction at the copy of its original parent. A
        // single pass would need the parent to come before its children in
        // the list, which nothing guarantees.
        Map<Action, Action> copies = new IdentityHashMap<>();
        List<Action> actions = new ArrayList<>();
        for (Action action : nullSafe(source.getActions())) {
            Action actionCopy = copyAction(action, copy);
            copies.put(action, actionCopy);
            actions.add(actionCopy);
        }
        for (Map.Entry<Action, Action> entry : copies.entrySet()) {
            Action originalParent = entry.getKey().getParentAction();
            if (originalParent != null) {
                entry.getValue().setParentAction(copies.get(originalParent));
            }
        }
        copy.setActions(actions);
        copy.setPassives(copyAll(source.getPassives(), p -> copyPassive(p, copy)));

        copy.setKind(source.getKind());
        // Feats D7: the Selection fields. A class CHOICE is always an Options
        // Selection, but copying every field keeps ClassCopierTest's
        // field-by-field guard meaningful (and V31 needs selection_type on
        // every CHOICE).
        copy.setSelectionType(source.getSelectionType());
        copy.setAbilityPurpose(source.getAbilityPurpose());
        copy.setAllowRepeat(source.isAllowRepeat());
        copy.setSelectionAbilities(new HashSet<>(source.getSelectionAbilities()));
        copy.setSpellLevel(source.getSpellLevel());
        copy.setSpellClass(source.getSpellClass());
        List<Feature> options = new ArrayList<>();
        for (Feature option : nullSafe(source.getOptions())) {
            Feature optionCopy = copyFeature(option);
            optionCopy.setParentFeature(copy);
            options.add(optionCopy);
        }
        copy.setOptions(options);
        copy.setPickCounts(copyAll(source.getPickCounts(), p -> new FeaturePickCount(null, copy, p.getLevel(), p.getPicks())));
        return copy;
    }

    private Action copyAction(Action source, Feature owner) {
        Action copy = new Action();
        copy.setFeature(owner);
        copy.setRequiresAttunement(source.isRequiresAttunement());
        copy.setWeaponAttack(source.isWeaponAttack());
        copy.setActionType(source.getActionType());
        copy.setAttack(source.isAttack());
        copy.setDescription(source.getDescription());
        copy.setName(source.getName());
        copy.setMainAbility(source.getMainAbility());
        copy.setAttackModifier(source.getAttackModifier());
        copy.setRange(source.getRange());
        copy.setDurationAmount(source.getDurationAmount());
        copy.setDurationUnit(source.getDurationUnit());
        copy.setUseCost(source.getUseCost());
        copy.setDamages(copyAll(source.getDamages(), d -> copyDamage(d, copy)));
        return copy;
    }

    private Damage copyDamage(Damage source, Action owner) {
        Damage copy = new Damage();
        copy.setAction(owner);
        copy.setDie(source.getDie());
        copy.setAmount(source.getAmount());
        copy.setBaseDamage(source.getBaseDamage());
        copy.setDamageType(source.getDamageType());
        copy.setValueSource(source.getValueSource());
        copy.setAbilityRef(source.getAbilityRef());
        copy.setCastQuantity(source.getCastQuantity());
        copy.setScalingRows(copyAll(source.getScalingRows(),
                r -> new DamageScalingRow(null, copy, r.getClassLevel(), r.getAmount(), r.getDie(), r.getFlatDamage())));
        return copy;
    }

    private Passive copyPassive(Passive source, Feature owner) {
        Passive copy = new Passive();
        copy.setFeature(owner);
        copy.setRequiresAttunement(source.isRequiresAttunement());
        copy.setName(source.getName());
        copy.setDescription(source.getDescription());
        copy.setModificationEffects(copyAll(source.getModificationEffects(), e -> copyModification(e, copy)));
        copy.setConditionEffects(copyAll(source.getConditionEffects(), e -> copyCondition(e, copy)));
        copy.setSpellEffects(copyAll(source.getSpellEffects(), e -> copySpellEffect(e, copy)));
        copy.setProficiencyEffects(copyAll(source.getProficiencyEffects(), e -> copyProficiency(e, copy)));
        return copy;
    }

    private ModificationEffect copyModification(ModificationEffect source, Passive owner) {
        ModificationEffect copy = new ModificationEffect();
        copy.setPassive(owner);
        copy.setTargetType(source.getTargetType());
        copy.setAdjustableValue(source.getAdjustableValue());
        copy.setSkillDefinition(source.getSkillDefinition());
        copy.setSavingThrowAbility(source.getSavingThrowAbility());
        copy.setSpeedType(source.getSpeedType());
        copy.setSenseType(source.getSenseType());
        copy.setType(source.getType());
        copy.setValueSource(source.getValueSource());
        copy.setFlatValue(source.getFlatValue());
        copy.setSourceAbility(source.getSourceAbility());
        copy.setLabel(source.getLabel());
        return copy;
    }

    private ConditionEffect copyCondition(ConditionEffect source, Passive owner) {
        ConditionEffect copy = new ConditionEffect();
        copy.setPassive(owner);
        copy.setCondition(source.getCondition());
        copy.setMode(source.getMode());
        return copy;
    }

    private SpellEffect copySpellEffect(SpellEffect source, Passive owner) {
        SpellEffect copy = new SpellEffect();
        copy.setPassive(owner);
        copy.setSpell(source.getSpell());
        copy.setAccessType(source.getAccessType());
        copy.setMaxUses(source.getMaxUses());
        copy.setRegainAt(source.getRegainAt());
        copy.setUseCost(source.getUseCost());
        return copy;
    }

    private static ProficiencyEffect copyProficiency(ProficiencyEffect source, Passive owner) {
        ProficiencyEffect copy = new ProficiencyEffect();
        copy.setPassive(owner);
        copy.setCategory(source.getCategory());
        copy.setValue(source.getValue());
        copy.setSkillDefinition(source.getSkillDefinition()); // shared, like copyModification
        copy.setLevel(source.getLevel());
        copy.setFirstClassOnly(source.isFirstClassOnly());
        return copy;
    }

    private static <T> List<T> copyAll(List<T> source, Function<T, T> copier) {
        List<T> copies = new ArrayList<>();
        for (T item : nullSafe(source)) {
            copies.add(copier.apply(item));
        }
        return copies;
    }

    private static <T> List<T> nullSafe(List<T> list) {
        return list == null ? List.of() : list;
    }
}
