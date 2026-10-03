package org.wolvitor.Classes.startup;

import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.ConditionEffect;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.entities.DamageScalingRow;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeatureSelectionValue;
import org.wolvitor.Classes.entities.FeatureUseRow;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.ProficiencyEffect;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedAction;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedActionDamage;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedModification;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedPassive;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedProficiency;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedSpellGrant;
import org.wolvitor.Classes.startup.SeedFeatureParts.Uses;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.SpellChoiceAccess;

import java.util.ArrayList;
import java.util.List;

// Writes the shared parts of a seeded feature (or option): its uses, actions
// and passives. Used by every content seed applier (species, feats, and the
// E5/E6 ones), always in the same two phases around a flush:
//
//   1. applyUsesScalars + clearChildren on every feature of the root;
//   2. flush (the caller's saveAndFlush), so the clears' DELETEs reach the
//      database before any replacement row -- feature_use_rows is unique on
//      (feature_id, level), and a same-flush clear()+add trips it (E0's C1);
//   3. addChildren, then flush again.
//
// Skills and spells are resolved by name; a miss throws, so the caller's
// transaction rolls back and seed_state is not bumped.
@Component
public class SeedFeatureWriter {

    private final SkillDefinitionRepository skillDefinitionRepository;
    private final SpellRepository spellRepository;

    public SeedFeatureWriter(SkillDefinitionRepository skillDefinitionRepository, SpellRepository spellRepository) {
        this.skillDefinitionRepository = skillDefinitionRepository;
        this.spellRepository = spellRepository;
    }

    public void applyUsesScalars(Feature feature, Uses uses) {
        feature.setUsesSource(uses == null ? null : uses.source());
        feature.setUsesFlat(uses == null ? null : uses.flat());
        feature.setUsesAbility(uses == null ? null : uses.ability());
        feature.setUsesPerLevelMultiplier(uses == null ? null : uses.perLevelMultiplier());
        feature.setRegainAt(uses == null ? null : uses.regainAt());
    }

    // Also clears the selection children (pick counts, allowed abilities,
    // allowed proficiency values): the first two are unique-keyed, and all
    // three are replaced by the caller in phase 3.
    public void clearChildren(Feature feature) {
        feature.getUseRows().clear();
        feature.getPickCounts().clear();
        feature.getSelectionAbilities().clear();
        feature.getAllowedValues().clear();
        if (feature.getActions() == null) feature.setActions(new ArrayList<>());
        if (feature.getPassives() == null) feature.setPassives(new ArrayList<>());
        feature.getActions().clear();
        feature.getPassives().clear();
    }

    public void addChildren(Feature feature, Uses uses, List<SeedAction> actions, List<SeedPassive> passives) {
        if (uses != null) {
            for (SeedFeatureParts.UseRow row : uses.rows()) {
                feature.getUseRows().add(new FeatureUseRow(null, feature, row.level(), row.maxUses()));
            }
        }
        for (SeedAction seed : actions) {
            feature.getActions().add(action(feature, seed));
        }
        for (SeedPassive seed : passives) {
            feature.getPassives().add(passive(feature, seed));
        }
    }

    // Character creation B2: the PROFICIENCY choice properties; all three seed
    // files carry them on every Selection.
    public void applyProficiencySelection(Feature feature, ProficencyLevel level, ClassScope scope, boolean requiresProficiency) {
        feature.setProficiencyLevel(level);
        feature.setClassScope(scope);
        feature.setRequiresProficiency(requiresProficiency);
    }

    // Character creation B3a: the SPELLS choice settings; all four seed files
    // carry them on every Selection (defaults on anything but a SPELLS one).
    public void applySpellChoice(Feature feature, boolean ritualOnly, boolean attackRollOnly, SpellChoiceAccess access,
                                 Integer uses, RegainAt regainAt) {
        feature.setRitualOnly(ritualOnly);
        feature.setAttackRollOnly(attackRollOnly);
        feature.setSpellAccess(access);
        feature.setSpellUses(uses);
        feature.setSpellRegainAt(regainAt);
    }

    public void addAllowedValues(Feature feature, List<String> values, List<String> skills) {
        values.forEach(v -> feature.getAllowedValues().add(FeatureSelectionValue.value(feature, v)));
        skills.forEach(name -> feature.getAllowedValues().add(FeatureSelectionValue.skill(feature, skill(name))));
    }

    private static Action action(Feature feature, SeedAction seed) {
        Action action = new Action(null, feature, seed.actionType(), seed.attack(), seed.description(), null,
                seed.mainAbility(), seed.range(), seed.durationAmount(), seed.durationUnit(), new ArrayList<>());
        action.setName(seed.name());
        action.setUseCost(seed.useCost());
        for (SeedActionDamage d : seed.damages()) {
            Damage damage = new Damage(null, action, d.die(), d.amount(), d.baseDamage(), d.damageType());
            damage.setValueSource(d.valueSource());
            damage.setAbilityRef(d.abilityRef());
            damage.setCastQuantity(d.castQuantity());
            for (SeedFeatureParts.ScalingRow r : d.scalingRows()) {
                damage.getScalingRows().add(new DamageScalingRow(null, damage, r.level(), r.amount(), r.die(), r.flatDamage()));
            }
            action.getDamages().add(damage);
        }
        return action;
    }

    private Passive passive(Feature feature, SeedPassive seed) {
        Passive passive = new Passive(null, feature, seed.name(), seed.description(),
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        for (SeedModification m : seed.modifications()) {
            ModificationEffect effect = new ModificationEffect();
            effect.setPassive(passive);
            effect.setTargetType(m.targetType());
            effect.setAdjustableValue(m.adjustableValue());
            effect.setSkillDefinition(m.skill() == null ? null : skill(m.skill()));
            effect.setSavingThrowAbility(m.savingThrowAbility());
            effect.setSpeedType(m.speedType());
            effect.setSenseType(m.senseType());
            effect.setType(m.type());
            effect.setValueSource(m.valueSource());
            effect.setFlatValue(m.flatValue());
            effect.setSourceAbility(m.sourceAbility());
            effect.setLabel(m.label());
            passive.getModificationEffects().add(effect);
        }
        for (SeedFeatureParts.SeedCondition c : seed.conditions()) {
            ConditionEffect effect = new ConditionEffect();
            effect.setPassive(passive);
            effect.setCondition(c.condition());
            effect.setMode(c.mode());
            passive.getConditionEffects().add(effect);
        }
        for (SeedSpellGrant g : seed.spells()) {
            SpellEffect effect = new SpellEffect();
            effect.setPassive(passive);
            effect.setSpell(spell(g.spellName()));
            effect.setAccessType(g.accessType());
            effect.setMaxUses(g.accessType() == SpellAccessType.LIMITED ? g.maxUses() : null);
            effect.setRegainAt(g.accessType() == SpellAccessType.LIMITED ? g.regainAt() : null);
            effect.setUseCost(1);
            passive.getSpellEffects().add(effect);
        }
        for (SeedProficiency g : seed.proficiencies()) {
            ProficiencyEffect effect = new ProficiencyEffect();
            effect.setPassive(passive);
            effect.setCategory(g.category());
            effect.setValue(g.value());
            effect.setSkillDefinition(g.skill() == null ? null : skill(g.skill()));
            effect.setLevel(g.level());
            effect.setFirstClassOnly(g.firstClassOnly());
            passive.getProficiencyEffects().add(effect);
        }
        return passive;
    }

    private SkillDefinition skill(String name) {
        return skillDefinitionRepository.findByNameIgnoreCase(name).orElseThrow(() -> new IllegalStateException(
                "Seed references skill '" + name + "', which is not in skill_definitions"));
    }

    private Spell spell(String name) {
        return spellRepository.findByCampaignIdIsNullAndNameIgnoreCase(name).orElseThrow(() -> new IllegalStateException(
                "Seed references spell '" + name + "', which is not a global spell"));
    }
}
