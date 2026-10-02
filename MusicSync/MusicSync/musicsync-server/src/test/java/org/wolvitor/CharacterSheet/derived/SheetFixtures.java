package org.wolvitor.CharacterSheet.derived;

import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.ProficiencyEffect;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Modifications.entities.CharacterValueModification;
import org.wolvitor.Modifications.entities.SavingThrowModification;
import org.wolvitor.Modifications.entities.SkillModification;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ModificationOrigin;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SpeedType;
import org.wolvitor.enums.ValueSource;

import java.util.ArrayList;
import java.util.List;

// In-memory entity graphs for the derived-sheet calculator tests (Tasks 6-11).
// Nothing is persisted: ids stay null, so identity is what links things.
public final class SheetFixtures {

    private SheetFixtures() {
    }

    // ---- character -------------------------------------------------------

    public static Character character() {
        return new Character();
    }

    public static Character character(Integer str, Integer dex, Integer con, Integer intel, Integer wis, Integer cha) {
        Character c = new Character();
        c.setStrength(str);
        c.setDexterity(dex);
        c.setConstitution(con);
        c.setIntelligence(intel);
        c.setWisdom(wis);
        c.setCharisma(cha);
        return c;
    }

    // ---- classes ---------------------------------------------------------

    public static CharacterClass characterClass(String name, Ability... saves) {
        CharacterClass cls = new CharacterClass();
        cls.setName(name);
        cls.setFeatures(new ArrayList<>());
        cls.setSavingThrowProficiencies(new ArrayList<>(List.of(saves)));
        return cls;
    }

    // Adds a class entry to the character.
    public static Class entry(Character c, CharacterClass cls, Integer level, boolean first) {
        Class entry = new Class();
        entry.setCharacter(c);
        entry.setName(cls == null ? "Unlinked" : cls.getName());
        entry.setLinkedClass(cls);
        entry.setLevel(level);
        entry.setFirstClass(first);
        c.getClasses().add(entry);
        return entry;
    }

    // A GRANTED feature at `level` on the class, carrying the given passives.
    public static Feature classFeature(CharacterClass cls, String name, int level, Passive... passives) {
        Feature feature = feature(name, level, passives);
        feature.setCharacterClass(cls);
        cls.getFeatures().add(feature);
        return feature;
    }

    public static Feature feature(String name, int level, Passive... passives) {
        Feature feature = new Feature();
        feature.setName(name);
        feature.setLevel(level);
        feature.setKind(FeatureKind.GRANTED);
        feature.setPassives(new ArrayList<>());
        for (Passive passive : passives) {
            passive.setFeature(feature);
            feature.getPassives().add(passive);
        }
        return feature;
    }

    // ---- choices (ids set: picks match by id) -----------------------------

    // A CHOICE feature of the given selection type at `level`, with an id.
    public static Feature choice(String name, long id, int level, SelectionType type) {
        Feature choice = feature(name, level);
        choice.setId(id);
        choice.setKind(FeatureKind.CHOICE);
        choice.setSelectionType(type);
        return choice;
    }

    // An OPTION feature under `selection`, with an id.
    public static Feature option(Feature selection, String name, long id) {
        Feature option = feature(name, selection.getLevel());
        option.setId(id);
        option.setKind(FeatureKind.OPTION);
        option.setParentFeature(selection);
        selection.getOptions().add(option);
        return option;
    }

    // One step-table row: from `level` on, `picks` picks.
    public static Feature pickCount(Feature selection, int level, int picks) {
        FeaturePickCount row = new FeaturePickCount();
        row.setFeature(selection);
        row.setLevel(level);
        row.setPicks(picks);
        selection.getPickCounts().add(row);
        return selection;
    }

    // An ABILITY choice that raises scores (B2a), allowing `picks` picks from `level` on.
    public static Feature scoreChoice(String name, long id, int level, int picks) {
        Feature choice = pickCount(choice(name, id, level, SelectionType.ABILITY), level, picks);
        choice.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        return choice;
    }

    // Nests `selection` under `option`, as an ASI's "Abilities" choice sits under its option.
    public static Feature nest(Feature option, Feature selection) {
        selection.setParentFeature(option);
        option.getOptions().add(selection);
        return selection;
    }

    // ---- species / feats -------------------------------------------------

    public static Species species(Character c, String name, Feature... features) {
        Species species = new Species();
        species.setName(name);
        species.setFeatures(new ArrayList<>(List.of(features)));
        c.setLinkedSpecies(species);
        return species;
    }

    public static CharacterFeat feat(Character c, String name, Feature... features) {
        Feat feat = new Feat();
        feat.setName(name);
        feat.setFeatures(new ArrayList<>(List.of(features)));
        CharacterFeat row = new CharacterFeat();
        row.setCharacter(c);
        row.setFeatName(name);
        row.setFeat(feat);
        c.getFeats().add(row);
        return row;
    }

    // A stored ability pick of the feat row for one of its Selections.
    public static CharacterFeatPick featAbilityPick(CharacterFeat row, Feature selection, Ability ability) {
        CharacterFeatPick pick = CharacterFeatPick.ability(row, selection, ability);
        row.getPicks().add(pick);
        return pick;
    }

    // B2b: a stored proficiency pick of the feat row -- a skill, or a value.
    public static CharacterFeatPick featSkillPick(CharacterFeat row, Feature selection, SkillDefinition skill) {
        CharacterFeatPick pick = CharacterFeatPick.skill(row, selection, skill);
        row.getPicks().add(pick);
        return pick;
    }

    public static CharacterFeatPick featValuePick(CharacterFeat row, Feature selection, String value) {
        CharacterFeatPick pick = CharacterFeatPick.value(row, selection, value);
        row.getPicks().add(pick);
        return pick;
    }

    // B2b: a FEAT choice at `level` with one pick, nested under `option`.
    public static Feature featChoice(Feature option, long id, int level) {
        return nest(option, pickCount(choice("Feat", id, level, SelectionType.FEAT), level, 1));
    }

    // ---- passives --------------------------------------------------------

    public static Passive passive(String name, ModificationEffect... effects) {
        Passive passive = new Passive(null, null, name, null, new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        for (ModificationEffect effect : effects) {
            effect.setPassive(passive);
            passive.getModificationEffects().add(effect);
        }
        return passive;
    }

    public static Passive grants(String name, ProficiencyEffect... effects) {
        Passive passive = passive(name);
        for (ProficiencyEffect effect : effects) {
            effect.setPassive(passive);
            passive.getProficiencyEffects().add(effect);
        }
        return passive;
    }

    // ---- modification effects --------------------------------------------

    public static ModificationEffect flat(ModificationType type, int value) {
        ModificationEffect e = new ModificationEffect();
        e.setType(type);
        e.setValueSource(ValueSource.FLAT);
        e.setFlatValue(value);
        e.setLabel(type + " " + value);
        return e;
    }

    public static ModificationEffect abilityModifier(ModificationType type, Ability source) {
        ModificationEffect e = new ModificationEffect();
        e.setType(type);
        e.setValueSource(ValueSource.ABILITY_MODIFIER);
        e.setSourceAbility(source);
        e.setLabel(type + " " + source + " mod");
        return e;
    }

    public static ModificationEffect sourced(ModificationType type, ValueSource source) {
        ModificationEffect e = new ModificationEffect();
        e.setType(type);
        e.setValueSource(source);
        e.setLabel(type + " " + source);
        return e;
    }

    public static ModificationEffect onValue(AdjustableValue slot, ModificationEffect e) {
        e.setTargetType(ModificationTargetType.ADJUSTABLE_VALUE);
        e.setAdjustableValue(slot);
        return e;
    }

    public static ModificationEffect onSave(Ability ability, ModificationEffect e) {
        e.setTargetType(ModificationTargetType.SAVING_THROW);
        e.setSavingThrowAbility(ability);
        return e;
    }

    public static ModificationEffect onSkill(SkillDefinition skill, ModificationEffect e) {
        e.setTargetType(ModificationTargetType.SKILL);
        e.setSkillDefinition(skill);
        return e;
    }

    public static ModificationEffect onSpeed(SpeedType type, ModificationEffect e) {
        e.setTargetType(ModificationTargetType.SPEED);
        e.setSpeedType(type);
        return e;
    }

    public static ModificationEffect onSense(SenseType type, ModificationEffect e) {
        e.setTargetType(ModificationTargetType.SENSE);
        e.setSenseType(type);
        return e;
    }

    public static ModificationEffect labelled(String label, ModificationEffect e) {
        e.setLabel(label);
        return e;
    }

    // ---- proficiency effects ---------------------------------------------

    public static ProficiencyEffect skillGrant(SkillDefinition skill, ProficencyLevel level) {
        ProficiencyEffect e = new ProficiencyEffect();
        e.setCategory(ProficiencyCategory.SKILL);
        e.setSkillDefinition(skill);
        e.setLevel(level);
        return e;
    }

    public static ProficiencyEffect grant(ProficiencyCategory category, String value, boolean firstClassOnly) {
        ProficiencyEffect e = new ProficiencyEffect();
        e.setCategory(category);
        e.setValue(value);
        e.setFirstClassOnly(firstClassOnly);
        return e;
    }

    // ---- stored speeds / senses -------------------------------------------

    public static SpeedEntry speedEntry(Character c, SpeedType type, int base) {
        SpeedEntry e = new SpeedEntry();
        e.setCharacter(c);
        e.setType(type);
        e.setBaseValue(base);
        c.getSpeeds().add(e);
        return e;
    }

    public static SenseEntry senseEntry(Character c, SenseType type, int base) {
        SenseEntry e = new SenseEntry();
        e.setCharacter(c);
        e.setType(type);
        e.setBaseValue(base);
        c.getSenses().add(e);
        return e;
    }

    // ---- skills ----------------------------------------------------------

    public static SkillDefinition skillDefinition(String name, Ability mainAbility) {
        SkillDefinition def = new SkillDefinition();
        def.setName(name);
        def.setMainAbility(mainAbility);
        return def;
    }

    public static CharacterSkill skill(Character c, SkillDefinition def, ProficencyLevel proficiency) {
        CharacterSkill skill = new CharacterSkill();
        skill.setCharacter(c);
        skill.setSkillDefinition(def);
        skill.setGoverningAbility(def.getMainAbility());
        skill.setProficiency(proficiency);
        c.getSkills().add(skill);
        return skill;
    }

    // ---- stored (MANUAL) modification rows -------------------------------

    public static CharacterValueModification manualValueMod(Character c, AdjustableValue slot, ModificationType type, int value) {
        CharacterValueModification m = new CharacterValueModification();
        m.setCharacter(c);
        m.setSlot(slot);
        m.setType(type);
        m.setOrigin(ModificationOrigin.MANUAL);
        m.setValue(value);
        m.setLabel("manual");
        c.getValueModifications().add(m);
        return m;
    }

    public static SavingThrowModification manualSaveMod(Character c, Ability ability, ModificationType type, int value) {
        SavingThrowModification m = new SavingThrowModification();
        m.setCharacter(c);
        m.setAbility(ability);
        m.setType(type);
        m.setOrigin(ModificationOrigin.MANUAL);
        m.setValue(value);
        m.setLabel("manual");
        c.getSavingThrowModifications().add(m);
        return m;
    }

    public static SkillModification manualSkillMod(CharacterSkill skill, ModificationType type, int value) {
        SkillModification m = new SkillModification();
        m.setCharacterSkill(skill);
        m.setType(type);
        m.setOrigin(ModificationOrigin.MANUAL);
        m.setValue(value);
        m.setLabel("manual");
        skill.getModifications().add(m);
        return m;
    }
}
