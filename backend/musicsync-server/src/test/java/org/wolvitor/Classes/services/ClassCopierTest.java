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
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.FeatureSelectionValue;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.ProficiencyEffect;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.ConditionEffectMode;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SpeedType;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.SpellSchool;
import org.wolvitor.enums.TimeUnit;
import org.wolvitor.enums.UsesSource;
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
        SkillDefinition medicine = skillDefinitionRepository.save(
                new SkillDefinition(null, "Medicine", Ability.WIS, Set.of()));

        CharacterClass cleric = new CharacterClass(null, null, "Cleric", new ArrayList<>());
        cleric.setSourceKey("cleric");
        cleric.setHitDie(Die.D8);
        cleric.setMainAbilities(new ArrayList<>(List.of(Ability.WIS, Ability.CHA)));
        cleric.setCasterProgression(CasterProgression.FULL);
        cleric.getSavingThrowProficiencies().addAll(List.of(Ability.WIS, Ability.CHA));
        cleric.setSpellcastingAbility(Ability.WIS);

        Feature feature = new Feature();
        feature.setCharacterClass(cleric);
        feature.setName("Channel Divinity");
        feature.setLevel(2);
        feature.setDescription("Channel divine energy.");
        feature.setUsesSource(UsesSource.FLAT);
        feature.setUsesFlat(1);
        feature.setRegainAt(RegainAt.SHORT_REST);
        feature.setSelectionType(SelectionType.ABILITY);
        feature.setAbilityPurpose(AbilityPurpose.SPELLCASTING);
        feature.setAllowRepeat(true);
        feature.getSelectionAbilities().add(Ability.WIS);
        feature.setSpellLevel(1);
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

        ProficiencyEffect proficiency = new ProficiencyEffect();
        proficiency.setPassive(passive);
        proficiency.setCategory(org.wolvitor.enums.ProficiencyCategory.SKILL);
        proficiency.setSkillDefinition(religion);
        proficiency.setLevel(org.wolvitor.enums.ProficencyLevel.EXPERTISE);
        proficiency.setFirstClassOnly(true);
        passive.getProficiencyEffects().add(proficiency);
        feature.getPassives().add(passive);

        cleric.getFeatures().add(expertiseChoice(cleric, religion, medicine));
        cleric.getFeatures().add(toolChoice(cleric));
        cleric.getFeatures().add(twoCategoryChoice(cleric));
        cleric.getFeatures().add(savingThrowChoice(cleric));
        cleric.getFeatures().add(spellChoice(cleric));

        return characterClassRepository.save(cleric);
    }

    // B2 choice properties, all off their defaults (ClassCopier must carry them).
    private Feature expertiseChoice(CharacterClass owner, SkillDefinition first, SkillDefinition second) {
        Feature choice = new Feature();
        choice.setCharacterClass(owner);
        choice.setKind(FeatureKind.CHOICE);
        choice.setName("Expertise");
        choice.setLevel(1);
        choice.setDescription("Double your proficiency.");
        choice.setActions(new ArrayList<>());
        choice.setPassives(new ArrayList<>());
        choice.setSelectionType(SelectionType.PROFICIENCY);
        choice.setProficiencyCategory(org.wolvitor.enums.ProficiencyCategory.SKILL);
        choice.setProficiencyLevel(org.wolvitor.enums.ProficencyLevel.EXPERTISE);
        choice.setRequiresProficiency(true);
        choice.setClassScope(ClassScope.FIRST_CLASS);
        choice.getAllowedValues().add(FeatureSelectionValue.skill(choice, first));
        choice.getAllowedValues().add(FeatureSelectionValue.skill(choice, second));
        choice.getPickCounts().add(new FeaturePickCount(null, choice, 1, 2));
        return choice;
    }

    private Feature toolChoice(CharacterClass owner) {
        Feature choice = new Feature();
        choice.setCharacterClass(owner);
        choice.setKind(FeatureKind.CHOICE);
        choice.setName("Tool Training");
        choice.setLevel(1);
        choice.setDescription("Pick a tool.");
        choice.setActions(new ArrayList<>());
        choice.setPassives(new ArrayList<>());
        choice.setSelectionType(SelectionType.PROFICIENCY);
        choice.setProficiencyCategory(org.wolvitor.enums.ProficiencyCategory.TOOL);
        choice.getAllowedValues().add(FeatureSelectionValue.value(choice, "SMITHS_TOOLS"));
        choice.getAllowedValues().add(FeatureSelectionValue.value(choice, "ALCHEMISTS_SUPPLIES"));
        choice.getPickCounts().add(new FeaturePickCount(null, choice, 1, 1));
        return choice;
    }

    // B2b choice properties, off their defaults.
    private Feature twoCategoryChoice(CharacterClass owner) {
        Feature choice = new Feature();
        choice.setCharacterClass(owner);
        choice.setKind(FeatureKind.CHOICE);
        choice.setName("Skilled");
        choice.setLevel(1);
        choice.setDescription("Skills or tools.");
        choice.setActions(new ArrayList<>());
        choice.setPassives(new ArrayList<>());
        choice.setSelectionType(SelectionType.PROFICIENCY);
        choice.setProficiencyCategory(org.wolvitor.enums.ProficiencyCategory.SKILL);
        choice.setSecondProficiencyCategory(org.wolvitor.enums.ProficiencyCategory.TOOL);
        choice.getPickCounts().add(new FeaturePickCount(null, choice, 1, 3));
        return choice;
    }

    private Feature savingThrowChoice(CharacterClass owner) {
        Feature choice = new Feature();
        choice.setCharacterClass(owner);
        choice.setKind(FeatureKind.CHOICE);
        choice.setName("Resilient");
        choice.setLevel(1);
        choice.setDescription("Raise one score and gain its save.");
        choice.setActions(new ArrayList<>());
        choice.setPassives(new ArrayList<>());
        choice.setSelectionType(SelectionType.ABILITY);
        choice.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        choice.getSelectionAbilities().add(Ability.STR);
        choice.setGrantsSavingThrow(true);
        choice.getPickCounts().add(new FeaturePickCount(null, choice, 1, 1));
        return choice;
    }

    // B3a spell choice settings, off their defaults.
    private Feature spellChoice(CharacterClass owner) {
        Feature choice = new Feature();
        choice.setCharacterClass(owner);
        choice.setKind(FeatureKind.CHOICE);
        choice.setName("Ritual Caster");
        choice.setLevel(1);
        choice.setDescription("Pick a ritual spell.");
        choice.setActions(new ArrayList<>());
        choice.setPassives(new ArrayList<>());
        choice.setSelectionType(SelectionType.SPELLS);
        choice.setSpellLevel(1);
        choice.setRitualOnly(true);
        choice.setAttackRollOnly(true);
        choice.setSpellAccess(org.wolvitor.enums.SpellChoiceAccess.LIMITED);
        choice.setSpellUses(2);
        choice.setSpellRegainAt(org.wolvitor.enums.RegainAt.SHORT_REST);
        choice.getPickCounts().add(new FeaturePickCount(null, choice, 1, 1));
        return choice;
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
        assertThat(copy.getSavingThrowProficiencies()).containsExactly(Ability.WIS, Ability.CHA);
        assertThat(copy.getSpellcastingAbility()).isEqualTo(Ability.WIS);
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
    void copyCarriesTheSpellChoiceSettings() {
        CharacterClass copy = copyAndReload(globalCleric());

        Feature spells = copy.getFeatures().stream().filter(f -> "Ritual Caster".equals(f.getName()))
                .findFirst().orElseThrow();
        assertThat(spells.isRitualOnly()).isTrue();
        assertThat(spells.isAttackRollOnly()).isTrue();
        assertThat(spells.getSpellAccess()).isEqualTo(org.wolvitor.enums.SpellChoiceAccess.LIMITED);
        assertThat(spells.getSpellUses()).isEqualTo(2);
        assertThat(spells.getSpellRegainAt()).isEqualTo(org.wolvitor.enums.RegainAt.SHORT_REST);
    }

    @Test
    void copyMatchesTheOriginalInEveryFieldButIdsAndOwners() {
        CharacterClass original = globalCleric();
        Long originalId = original.getId();

        CharacterClass copy = copyAndReload(original);
        CharacterClass reloadedOriginal = characterClassRepository.findById(originalId).orElseThrow();

        // Compared per feature, not as a list, so a failure names the
        // differing field instead of just "element not matched".
        assertThat(copy.getFeatures()).hasSameSizeAs(reloadedOriginal.getFeatures());
        assertThat(copy.getFeatures())
                .usingRecursiveComparison()
                .ignoringCollectionOrder()
                .ignoringFieldsMatchingRegexes("(.*\\.)?id", "(.*\\.)?characterClass", "(.*\\.)?feature",
                        "(.*\\.)?action", "(.*\\.)?passive", "(.*\\.)?parentAction")
                .isEqualTo(reloadedOriginal.getFeatures());
    }

    // Subclasses D1/D2/D4: a CHOICE's options and step table and a
    // SUBCLASS_SELECTION's kind survive the copy, and every copied row hangs
    // off the copied tree, never the source.
    private CharacterClass fighterWithChoices() {
        CharacterClass fighter = new CharacterClass(null, null, "Fighter", new ArrayList<>());
        fighter.setHitDie(Die.D10);

        Feature choice = new Feature();
        choice.setCharacterClass(fighter);
        choice.setKind(FeatureKind.CHOICE);
        choice.setName("Fighting Style");
        choice.setLevel(1);
        choice.setDescription("Pick a fighting style.");
        choice.setActions(new ArrayList<>());
        choice.setPassives(new ArrayList<>());
        choice.getPickCounts().add(new FeaturePickCount(null, choice, 1, 1));
        choice.getPickCounts().add(new FeaturePickCount(null, choice, 6, 2));
        choice.getOptions().add(optionOf(choice, "Archery"));
        choice.getOptions().add(optionOf(choice, "Defense"));
        fighter.getFeatures().add(choice);

        Feature selection = new Feature();
        selection.setCharacterClass(fighter);
        selection.setKind(FeatureKind.SUBCLASS_SELECTION);
        selection.setName("Martial Archetype");
        selection.setLevel(3);
        selection.setDescription("Choose an archetype.");
        selection.setActions(new ArrayList<>());
        selection.setPassives(new ArrayList<>());
        fighter.getFeatures().add(selection);
        return fighter;
    }

    private Feature optionOf(Feature choice, String name) {
        Feature option = new Feature();
        option.setParentFeature(choice);
        option.setKind(FeatureKind.OPTION);
        option.setName(name);
        option.setLevel(choice.getLevel());
        option.setDescription(name + " description");
        option.setActions(new ArrayList<>());
        option.setPassives(new ArrayList<>());
        option.getActions().add(action(option, name + " strike", ActionType.ACTION));
        Passive passive = new Passive();
        passive.setFeature(option);
        passive.setName(name + " passive");
        passive.setDescription("Passive of " + name);
        passive.setModificationEffects(new ArrayList<>());
        passive.setConditionEffects(new ArrayList<>());
        passive.setSpellEffects(new ArrayList<>());
        option.getPassives().add(passive);
        return option;
    }

    @Test
    void copyCarriesKindsOptionsAndPickCountsOntoTheCopiedTree() {
        CharacterClass source = fighterWithChoices();
        Feature sourceChoice = source.getFeatures().get(0);
        Feature sourceSelection = source.getFeatures().get(1);

        CharacterClass copy = classCopier.copy(source, 7L, "Fighter (Homebrew)");

        assertThat(copy.getFeatures()).extracting(Feature::getKind)
                .containsExactly(FeatureKind.CHOICE, FeatureKind.SUBCLASS_SELECTION);
        Feature choice = copy.getFeatures().get(0);
        Feature selection = copy.getFeatures().get(1);
        assertThat(choice).isNotSameAs(sourceChoice);
        assertThat(selection).isNotSameAs(sourceSelection);
        assertThat(choice.getCharacterClass()).isSameAs(copy);
        assertThat(selection.getCharacterClass()).isSameAs(copy);
        assertThat(choice.getParentFeature()).isNull();

        assertThat(choice.getOptions()).hasSize(2);
        for (int i = 0; i < 2; i++) {
            Feature option = choice.getOptions().get(i);
            Feature sourceOption = sourceChoice.getOptions().get(i);
            assertThat(option).isNotSameAs(sourceOption);
            assertThat(option.getKind()).isEqualTo(FeatureKind.OPTION);
            assertThat(option.getName()).isEqualTo(sourceOption.getName());
            assertThat(option.getLevel()).isEqualTo(1);
            assertThat(option.getParentFeature()).isSameAs(choice);
            assertThat(option.getCharacterClass()).isNull();
            assertThat(option.getOptions()).isEmpty();
            assertThat(option.getActions()).singleElement().satisfies(a -> {
                assertThat(a).isNotSameAs(sourceOption.getActions().get(0));
                assertThat(a.getFeature()).isSameAs(option);
                assertThat(a.getName()).isEqualTo(sourceOption.getActions().get(0).getName());
            });
            assertThat(option.getPassives()).singleElement().satisfies(p -> {
                assertThat(p).isNotSameAs(sourceOption.getPassives().get(0));
                assertThat(p.getFeature()).isSameAs(option);
                assertThat(p.getName()).isEqualTo(sourceOption.getPassives().get(0).getName());
            });
        }

        assertThat(choice.getPickCounts()).hasSize(2);
        for (int i = 0; i < 2; i++) {
            FeaturePickCount row = choice.getPickCounts().get(i);
            assertThat(row).isNotSameAs(sourceChoice.getPickCounts().get(i));
            assertThat(row.getFeature()).isSameAs(choice);
        }
        assertThat(choice.getPickCounts()).extracting(FeaturePickCount::getLevel).containsExactly(1, 6);
        assertThat(choice.getPickCounts()).extracting(FeaturePickCount::getPicks).containsExactly(1, 2);
        assertThat(selection.getOptions()).isEmpty();
        assertThat(selection.getPickCounts()).isEmpty();

        // The copied tree also persists through the cascades alone.
        CharacterClass saved = characterClassRepository.save(copy);
        entityManager.flush();
        entityManager.clear();
        CharacterClass reloaded = characterClassRepository.findById(saved.getId()).orElseThrow();
        Feature reloadedChoice = reloaded.getFeatures().stream()
                .filter(f -> f.getKind() == FeatureKind.CHOICE).findFirst().orElseThrow();
        assertThat(reloadedChoice.getOptions()).extracting(Feature::getName).containsExactly("Archery", "Defense");
        assertThat(reloadedChoice.getOptions()).allSatisfy(o -> {
            assertThat(o.getParentFeature().getId()).isEqualTo(reloadedChoice.getId());
            assertThat(o.getActions()).hasSize(1);
            assertThat(o.getPassives()).hasSize(1);
        });
        assertThat(reloadedChoice.getPickCounts()).extracting(FeaturePickCount::getLevel).containsExactly(1, 6);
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
