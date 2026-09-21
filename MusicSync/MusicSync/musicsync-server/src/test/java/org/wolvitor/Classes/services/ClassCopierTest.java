package org.wolvitor.Classes.services;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.ConditionEffect;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.ConditionEffectMode;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SpeedType;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.SpellSchool;
import org.wolvitor.enums.TimeUnit;
import org.wolvitor.enums.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

// Real Hibernate/H2 round trip for the class deep copy (class-model-merge
// Task 6): the copy must persist as a fully separate tree through the
// cascades alone, with every sub-action re-pointed at its copied parent.
@DataJpaTest
@Import(ClassCopier.class)
class ClassCopierTest {

    @Autowired
    private ClassCopier classCopier;
    @Autowired
    private CharacterClassRepository characterClassRepository;
    @Autowired
    private SpellRepository spellRepository;
    @Autowired
    private SkillDefinitionRepository skillDefinitionRepository;
    @Autowired
    private EntityManager entityManager;

    // Every field below is set to a non-default value on purpose, even where
    // the service's validation would never allow the combination (e.g. a
    // skill AND a saving throw on one modification effect): a field the
    // copier forgets then differs between original and copy instead of
    // being null on both sides.
    private CharacterClass globalCleric() {
        Spell spell = spellRepository.save(new Spell(null, null, "Sacred Flame", 0, SpellSchool.EVOCATION,
                CastingTime.ACTION, 1, RangeType.RANGED, 60, AreaOfEffectShape.NONE, null, null, true, true,
                false, null, false, false, 0, DurationUnit.INSTANTANEOUS, "Radiant flame.", ""));
        SkillDefinition religion = skillDefinitionRepository.save(
                new SkillDefinition(null, "Religion", Ability.INT, Set.of()));

        CharacterClass cleric = new CharacterClass(null, null, "Cleric", new ArrayList<>());
        cleric.setSourceKey("cleric");
        cleric.setHitDie(Die.D8);
        cleric.setMainAbilities(new ArrayList<>(List.of(Ability.WIS, Ability.CHA)));
        cleric.setCasterProgression(CasterProgression.FULL);

        Feature feature = new Feature();
        feature.setCharacterClass(cleric);
        feature.setName("Channel Divinity");
        feature.setLevel(2);
        feature.setDescription("Channel divine energy.");
        feature.setMaxUses(1);
        feature.setRegainAt(RegainAt.SHORT_REST);
        feature.setActions(new ArrayList<>());
        feature.setPassives(new ArrayList<>());
        cleric.getFeatures().add(feature);

        Action parent = action(feature, "Turn Undead", ActionType.ACTION);
        Action child = action(feature, "Destroy Undead", ActionType.BONUS_ACTION);
        child.setParentAction(parent);
        Damage damage = new Damage();
        damage.setAction(child);
        damage.setDie(DamageDie.D8);
        damage.setAmount(2);
        damage.setBaseDamage(3);
        damage.setDamageType(DamageTypes.RADIANT);
        damage.setValueSource(ValueSource.ABILITY_MODIFIER);
        damage.setAbilityRef(Ability.WIS);
        damage.setCastQuantity(2);
        child.getDamages().add(damage);
        feature.getActions().add(parent);
        feature.getActions().add(child);

        Passive passive = new Passive();
        passive.setFeature(feature);
        passive.setName("Blessed Healer");
        passive.setDescription("Heal yourself too.");
        passive.setRequiresAttunement(true);
        passive.setModificationEffects(new ArrayList<>());
        passive.setConditionEffects(new ArrayList<>());
        passive.setSpellEffects(new ArrayList<>());

        ModificationEffect modification = new ModificationEffect();
        modification.setPassive(passive);
        modification.setTargetType(ModificationTargetType.SKILL);
        modification.setAdjustableValue(AdjustableValue.WISDOM);
        modification.setSkillDefinition(religion);
        modification.setSavingThrowAbility(Ability.CON);
        modification.setSpeedType(SpeedType.FLYING);
        modification.setSenseType(SenseType.DARKVISION);
        modification.setType(ModificationType.BONUS);
        modification.setValueSource(ValueSource.FLAT);
        modification.setFlatValue(2);
        modification.setSourceAbility(Ability.WIS);
        modification.setLabel("Divine favour");
        passive.getModificationEffects().add(modification);

        ConditionEffect condition = new ConditionEffect();
        condition.setPassive(passive);
        condition.setCondition(Conditions.FRIGHTENED);
        condition.setMode(ConditionEffectMode.IMMUNE);
        passive.getConditionEffects().add(condition);

        SpellEffect spellEffect = new SpellEffect();
        spellEffect.setPassive(passive);
        spellEffect.setSpell(spell);
        spellEffect.setAccessType(SpellAccessType.LIMITED);
        spellEffect.setMaxUses(3);
        spellEffect.setRegainAt(RegainAt.LONG_REST);
        passive.getSpellEffects().add(spellEffect);
        feature.getPassives().add(passive);

        return characterClassRepository.save(cleric);
    }

    private Action action(Feature feature, String name, ActionType type) {
        Action action = new Action();
        action.setFeature(feature);
        action.setName(name);
        action.setActionType(type);
        action.setAttack(true);
        action.setDescription(name + " description");
        action.setMainAbility(Ability.WIS);
        action.setAttackModifier(1);
        action.setRange(30);
        action.setDurationAmount(1);
        action.setDurationUnit(TimeUnit.MINUTES);
        action.setRequiresAttunement(true);
        action.setWeaponAttack(true);
        action.setDamages(new ArrayList<>());
        return action;
    }

    private CharacterClass copyAndReload(CharacterClass source) {
        CharacterClass saved = characterClassRepository.save(classCopier.copy(source, 7L, "Cleric (Homebrew)"));
        entityManager.flush();
        entityManager.clear();
        return characterClassRepository.findById(saved.getId()).orElseThrow();
    }

    @Test
    void copyIsANewTreeInTheCampaignWithTheSameRules() {
        CharacterClass original = globalCleric();

        CharacterClass copy = copyAndReload(original);

        assertThat(copy.getId()).isNotEqualTo(original.getId());
        assertThat(copy.getCampaignId()).isEqualTo(7L);
        assertThat(copy.getName()).isEqualTo("Cleric (Homebrew)");
        assertThat(copy.getHitDie()).isEqualTo(Die.D8);
        assertThat(copy.getMainAbilities()).containsExactly(Ability.WIS, Ability.CHA);
        assertThat(copy.getCasterProgression()).isEqualTo(CasterProgression.FULL);
        assertThat(copy.getSourceKey()).isNull();
        assertThat(copy.getReplacesClass()).isNull();

        Feature copiedFeature = copy.getFeatures().get(0);
        Feature originalFeature = original.getFeatures().get(0);
        assertThat(copiedFeature.getId()).isNotEqualTo(originalFeature.getId());
        assertThat(copiedFeature.getActions()).extracting(Action::getId)
                .doesNotContainAnyElementsOf(originalFeature.getActions().stream().map(Action::getId).toList());
        assertThat(copiedFeature.getPassives().get(0).getId())
                .isNotEqualTo(originalFeature.getPassives().get(0).getId());
    }

    @Test
    void copiedSubActionPointsAtTheCopiedParent() {
        CharacterClass original = globalCleric();

        CharacterClass copy = copyAndReload(original);

        List<Action> actions = copy.getFeatures().get(0).getActions();
        Action parent = actions.stream().filter(a -> a.getParentAction() == null).findFirst().orElseThrow();
        Action child = actions.stream().filter(a -> a.getParentAction() != null).findFirst().orElseThrow();
        assertThat(child.getParentAction().getId()).isEqualTo(parent.getId());
        assertThat(parent.getName()).isEqualTo("Turn Undead");
        assertThat(child.getDamages()).singleElement()
                .satisfies(d -> assertThat(d.getAction().getId()).isEqualTo(child.getId()));
    }

    // Guards against a field added to any class-tree entity later and
    // forgotten in ClassCopier. Only ids and owner back-references are
    // ignored -- the owners necessarily point at different rows (the copy's
    // parents), and parentAction is checked by id in the test above. Names
    // are compared. Collection order is ignored because the reload query has
    // no ORDER BY, so the two action lists may come back in either order.
    @Test
    void copyMatchesTheOriginalInEveryFieldButIdsAndOwners() {
        CharacterClass original = globalCleric();
        Long originalId = original.getId();

        CharacterClass copy = copyAndReload(original);
        CharacterClass reloadedOriginal = characterClassRepository.findById(originalId).orElseThrow();

        // Compared per feature, not as a list, so a failure names the
        // differing field instead of just "element not matched".
        assertThat(copy.getFeatures()).hasSameSizeAs(reloadedOriginal.getFeatures());
        assertThat(copy.getFeatures().get(0))
                .usingRecursiveComparison()
                .ignoringCollectionOrder()
                .ignoringFieldsMatchingRegexes("(.*\\.)?id", "(.*\\.)?characterClass", "(.*\\.)?feature",
                        "(.*\\.)?action", "(.*\\.)?passive", "(.*\\.)?parentAction")
                .isEqualTo(reloadedOriginal.getFeatures().get(0));
    }

    @Test
    void editingTheCopyLeavesTheOriginalUnchanged() {
        CharacterClass original = globalCleric();
        Long originalId = original.getId();

        CharacterClass copy = copyAndReload(original);
        copy.getFeatures().get(0).setDescription("Edited in the campaign.");
        characterClassRepository.save(copy);
        entityManager.flush();
        entityManager.clear();

        CharacterClass reloadedOriginal = characterClassRepository.findById(originalId).orElseThrow();
        assertThat(reloadedOriginal.getFeatures().get(0).getDescription()).isEqualTo("Channel divine energy.");
    }
}
