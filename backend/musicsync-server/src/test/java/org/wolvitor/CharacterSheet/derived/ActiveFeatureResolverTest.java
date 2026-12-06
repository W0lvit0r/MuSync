package org.wolvitor.CharacterSheet.derived;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.characterClass;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.choice;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.featAbilityPick;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.featChoice;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.featSkillPick;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.featValuePick;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.nest;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.option;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.pickCount;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.scoreChoice;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.skillDefinition;

class ActiveFeatureResolverTest {

    private static Feature feature(String name, int level, FeatureKind kind) {
        Feature feature = new Feature();
        feature.setName(name);
        feature.setLevel(level);
        feature.setKind(kind);
        return feature;
    }

    private static Class entry(CharacterClass linked, Subclass sub, Integer level, boolean first) {
        Class entry = new Class();
        entry.setLinkedClass(linked);
        entry.setLinkedSubclass(sub);
        entry.setLevel(level);
        entry.setFirstClass(first);
        return entry;
    }

    private static CharacterClass cleric() {
        CharacterClass cls = new CharacterClass();
        cls.setName("Cleric");
        cls.setFeatures(new ArrayList<>(List.of(
                feature("Cleric L1", 1, FeatureKind.GRANTED),
                feature("Cleric L5", 5, FeatureKind.GRANTED),
                feature("Cleric Choice", 1, FeatureKind.CHOICE))));
        return cls;
    }

    @Test
    void resolvesClassSubclassSpeciesAndFeatInOrder() {
        Subclass subclass = new Subclass();
        subclass.setFeatures(new ArrayList<>(List.of(feature("Sub L1", 1, FeatureKind.GRANTED))));
        Species species = new Species();
        species.setName("Elf");
        species.setFeatures(new ArrayList<>(List.of(
                feature("Species L1", 1, FeatureKind.GRANTED),
                feature("Species L5", 5, FeatureKind.GRANTED))));
        Feat feat = new Feat();
        feat.setName("Alert");
        feat.setFeatures(new ArrayList<>(List.of(feature("Feat part", 1, FeatureKind.GRANTED))));
        CharacterFeat row = new CharacterFeat();
        row.setFeat(feat);

        List<ActiveFeature> result = ActiveFeatureResolver.resolve(
                List.of(entry(cleric(), subclass, 3, true)), species, null, List.of(row), PickIndex.EMPTY);

        assertEquals(List.of("Cleric L1", "Sub L1", "Species L1", "Feat part"),
                result.stream().map(a -> a.feature().getName()).toList());
        assertEquals(List.of("Cleric", "Cleric", "Elf", "Alert"),
                result.stream().map(ActiveFeature::sourceName).toList());
        assertEquals(List.of(3, 3, 3, 3), result.stream().map(ActiveFeature::levelBasis).toList());
        assertEquals(List.of(true, true, false, false), result.stream().map(ActiveFeature::fromFirstClass).toList());
    }

    @Test
    void aBackgroundsPartsFollowTheSpeciesAtTheTotalLevel() {
        Species species = new Species();
        species.setName("Elf");
        species.setFeatures(new ArrayList<>(List.of(feature("Species L1", 1, FeatureKind.GRANTED))));
        Background background = new Background();
        background.setName("Acolyte");
        background.getFeatures().add(feature("Shelter", 1, FeatureKind.GRANTED));
        Feature unpicked = pickCount(choice("Unpicked", 40L, 1, SelectionType.OPTIONS), 1, 1);
        background.getFeatures().add(unpicked);
        Feat feat = new Feat();
        feat.setName("Alert");
        feat.setFeatures(new ArrayList<>(List.of(feature("Feat part", 1, FeatureKind.GRANTED))));
        CharacterFeat row = new CharacterFeat();
        row.setFeat(feat);

        List<ActiveFeature> result = ActiveFeatureResolver.resolve(
                List.of(entry(cleric(), null, 3, true)), species, background, List.of(row), PickIndex.EMPTY);

        assertEquals(List.of("Cleric L1", "Species L1", "Shelter", "Feat part"), names(result));
        ActiveFeature shelter = result.get(2);
        assertEquals("Acolyte", shelter.sourceName());
        assertEquals(3, shelter.levelBasis());
        assertEquals(false, shelter.fromFirstClass());
    }

    @Test
    void aBackgroundsPickedOptionIsActive() {
        Background background = new Background();
        background.setName("Acolyte");
        Feature choice = pickCount(choice("Devotion", 40L, 1, SelectionType.OPTIONS), 1, 1);
        Feature kept = option(choice, "Kept", 41L);
        option(choice, "Other", 42L);
        background.getFeatures().add(choice);

        List<Feature> active = ActiveFeatureResolver.backgroundFeatures(background,
                picks(optionPick(10L, choice, kept))).toList();

        assertEquals(List.of(kept), active);
        assertEquals(0, ActiveFeatureResolver.backgroundFeatures(null, PickIndex.EMPTY).count());
    }

    @Test
    void aBackgroundsChoiceIsASourceAfterTheSpecies() {
        Background background = new Background();
        background.setName("Acolyte");
        Species species = new Species();
        species.setName("Elf");

        List<CharacterChoices.Source> sources = CharacterChoices.sources(List.of(), species, background, 4);

        assertEquals(List.of(CharacterChoices.Owner.SPECIES, CharacterChoices.Owner.BACKGROUND),
                sources.stream().map(CharacterChoices.Source::owner).toList());
        assertEquals(4, sources.get(1).levelBasis());
        assertEquals(1, CharacterChoices.sources(List.of(), species, 4).size());
    }

    @Test
    void nullLevelEntryContributesNothing() {
        assertEquals(0, ActiveFeatureResolver.grantedClassFeatures(entry(cleric(), null, null, true), PickIndex.EMPTY)
                .count());
    }

    @Test
    void unlinkedEntryHasNoFeaturesButItsLevelCounts() {
        Class unlinked = entry(null, null, 4, false);
        assertEquals(0, ActiveFeatureResolver.grantedClassFeatures(unlinked, PickIndex.EMPTY).count());
        assertEquals(4, ActiveFeatureResolver.totalLevel(List.of(unlinked)));
        assertTrue(ActiveFeatureResolver.resolve(List.of(unlinked), null, null, List.of(), PickIndex.EMPTY).isEmpty());
    }

    @Test
    void emptyEntriesAreLevelOne() {
        assertEquals(1, ActiveFeatureResolver.totalLevel(List.of()));
    }

    // ---- picks (character creation B8/B9) -----------------------------------

    private static CharacterClass classWith(String name, Feature... features) {
        CharacterClass cls = characterClass(name);
        cls.getFeatures().addAll(List.of(features));
        return cls;
    }

    // An OPTIONS choice at `level` allowing `picks` picks from that level on.
    private static Feature options(String name, long id, int level, int picks) {
        return pickCount(choice(name, id, level, SelectionType.OPTIONS), level, picks);
    }

    private static Feature proficiencies(String name, long id, ProficiencyCategory category, int picks) {
        Feature selection = pickCount(choice(name, id, 1, SelectionType.PROFICIENCY), 1, picks);
        selection.setProficiencyCategory(category);
        return selection;
    }

    private static CharacterPick withId(long id, CharacterPick pick) {
        pick.setId(id);
        return pick;
    }

    private static CharacterPick optionPick(long id, Feature selection, Feature option) {
        return withId(id, CharacterPick.option(null, selection, option));
    }

    private static SkillDefinition skill(long id, String name) {
        SkillDefinition skill = skillDefinition(name, Ability.DEX);
        skill.setId(id);
        return skill;
    }

    private static PickIndex picks(CharacterPick... picks) {
        return PickIndex.of(List.of(picks));
    }

    private static List<String> names(List<ActiveFeature> active) {
        return active.stream().map(a -> a.feature().getName()).toList();
    }

    @Test
    void pickedOptionIsActive() {
        Feature style = options("Fighting Style", 1L, 1, 1);
        Feature defense = option(style, "Defense", 2L);
        option(style, "Dueling", 3L);

        List<ActiveFeature> result = ActiveFeatureResolver.resolve(
                List.of(entry(classWith("Fighter", style), null, 1, true)), null, null, List.of(),
                picks(optionPick(10L, style, defense)));

        assertEquals(1, result.size());
        assertSame(defense, result.get(0).feature());
        assertEquals("Fighter", result.get(0).sourceName());
        assertEquals(1, result.get(0).levelBasis());
        assertTrue(result.get(0).fromFirstClass());
    }

    @Test
    void unpickedOptionIsNot() {
        Feature style = options("Fighting Style", 1L, 1, 1);
        Feature defense = option(style, "Defense", 2L);
        option(style, "Dueling", 3L);
        CharacterClass fighter = classWith("Fighter", feature("Second Wind", 1, FeatureKind.GRANTED), style);

        List<ActiveFeature> result = ActiveFeatureResolver.resolve(
                List.of(entry(fighter, null, 1, true)), null, null, List.of(), picks(optionPick(10L, style, defense)));

        assertEquals(List.of("Second Wind", "Defense"), names(result));
    }

    @Test
    void noPicksMeansGrantedOnly() {
        Feature style = options("Fighting Style", 1L, 1, 1);
        option(style, "Defense", 2L);
        CharacterClass fighter = classWith("Fighter", feature("Second Wind", 1, FeatureKind.GRANTED), style);

        List<ActiveFeature> result = ActiveFeatureResolver.resolve(
                List.of(entry(fighter, null, 1, true)), null, null, List.of(), PickIndex.EMPTY);

        assertEquals(List.of("Second Wind"), names(result));
    }

    @Test
    void nestedPickedOptionIsActive() {
        Feature outer = options("Outer", 1L, 1, 1);
        Feature a = option(outer, "A", 2L);
        Feature inner = options("Inner", 3L, 1, 1);
        a.getOptions().add(inner);
        Feature b = option(inner, "B", 4L);
        option(inner, "C", 5L);

        List<ActiveFeature> result = ActiveFeatureResolver.resolve(
                List.of(entry(classWith("Fighter", outer), null, 1, true)), null, null, List.of(),
                picks(optionPick(10L, outer, a), optionPick(11L, inner, b)));

        assertEquals(List.of("A", "B"), names(result));
    }

    @Test
    void nestedPickWithoutItsParentIsIgnored() {
        Feature outer = options("Outer", 1L, 1, 1);
        Feature a = option(outer, "A", 2L);
        Feature inner = options("Inner", 3L, 1, 1);
        a.getOptions().add(inner);
        Feature b = option(inner, "B", 4L);

        List<ActiveFeature> result = ActiveFeatureResolver.resolve(
                List.of(entry(classWith("Fighter", outer), null, 1, true)), null, null, List.of(),
                picks(optionPick(11L, inner, b)));

        assertTrue(result.isEmpty());
    }

    @Test
    void closedChoiceIsIgnored() {
        Feature style = options("Fighting Style", 1L, 3, 1);
        Feature defense = option(style, "Defense", 2L);

        List<ActiveFeature> result = ActiveFeatureResolver.resolve(
                List.of(entry(classWith("Fighter", style), null, 2, true)), null, null, List.of(),
                picks(optionPick(10L, style, defense)));

        assertTrue(result.isEmpty());
    }

    @Test
    void scopeMismatchIsIgnored() {
        Feature style = options("Fighting Style", 1L, 1, 1);
        style.setClassScope(ClassScope.FIRST_CLASS);
        Feature defense = option(style, "Defense", 2L);
        PickIndex picks = picks(optionPick(10L, style, defense));
        CharacterClass fighter = classWith("Fighter", style);

        assertTrue(ActiveFeatureResolver.resolve(
                List.of(entry(fighter, null, 1, false)), null, null, List.of(), picks).isEmpty());
        assertEquals(List.of("Defense"), names(ActiveFeatureResolver.resolve(
                List.of(entry(fighter, null, 1, true)), null, null, List.of(), picks)));
    }

    @Test
    void surplusPicksAreIgnored() {
        Feature style = options("Fighting Style", 1L, 1, 1);
        Feature defense = option(style, "Defense", 2L);
        Feature dueling = option(style, "Dueling", 3L);

        // Handed over newest first: the pick's id decides, not the list order.
        List<ActiveFeature> result = ActiveFeatureResolver.resolve(
                List.of(entry(classWith("Fighter", style), null, 1, true)), null, null, List.of(),
                picks(optionPick(11L, style, defense), optionPick(10L, style, dueling)));

        assertEquals(List.of("Dueling"), names(result));
    }

    @Test
    void subclassAndSpeciesOptionsAreActive() {
        Subclass champion = new Subclass();
        champion.setName("Champion");
        Feature extraStyle = options("Additional Fighting Style", 1L, 3, 1);
        Feature archery = option(extraStyle, "Archery", 2L);
        champion.getFeatures().add(extraStyle);
        Species species = new Species();
        species.setName("Dragonborn");
        Feature ancestry = options("Draconic Ancestry", 3L, 1, 1);
        Feature red = option(ancestry, "Red", 4L);
        species.setFeatures(new ArrayList<>(List.of(ancestry)));

        List<ActiveFeature> result = ActiveFeatureResolver.resolve(
                List.of(entry(classWith("Fighter"), champion, 3, true)), species, null, List.of(),
                picks(optionPick(10L, extraStyle, archery), optionPick(11L, ancestry, red)));

        assertEquals(List.of("Archery", "Red"), names(result));
        // A subclass option is sourced like the subclass's granted features: to the class.
        assertEquals(List.of("Fighter", "Dragonborn"), result.stream().map(ActiveFeature::sourceName).toList());
        assertEquals(List.of(3, 3), result.stream().map(ActiveFeature::levelBasis).toList());
        assertEquals(List.of(true, false), result.stream().map(ActiveFeature::fromFirstClass).toList());
    }

    @Test
    void pickGrantsCarryLevelAndSource() {
        Feature expertise = proficiencies("Expertise", 1L, ProficiencyCategory.SKILL, 1);
        expertise.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        Feature instrument = proficiencies("Instrument", 2L, ProficiencyCategory.TOOL, 1);
        SkillDefinition stealth = skill(7L, "Stealth");
        Class entry = entry(classWith("Bard", expertise, instrument), null, 3, true);

        List<PassiveEffects.Grant> grants = ActiveFeatureResolver.pickGrants(List.of(entry), null, null, 3,
                picks(withId(10L, CharacterPick.skill(null, expertise, stealth)),
                        withId(11L, CharacterPick.value(null, instrument, "LUTE"))));

        assertEquals(2, grants.size());
        PassiveEffects.Grant skillGrant = grants.get(0);
        assertEquals(ProficiencyCategory.SKILL, skillGrant.category());
        assertSame(stealth, skillGrant.skill());
        assertEquals(ProficencyLevel.EXPERTISE, skillGrant.level());
        assertNull(skillGrant.value());
        assertSame(expertise, skillGrant.source().feature());
        assertEquals("Bard", skillGrant.source().sourceName());
        assertEquals(3, skillGrant.source().levelBasis());
        PassiveEffects.Grant toolGrant = grants.get(1);
        assertEquals(ProficiencyCategory.TOOL, toolGrant.category());
        assertEquals("LUTE", toolGrant.value());
        assertNull(toolGrant.skill());
        assertNull(toolGrant.level());
    }

    @Test
    void pickGrantsRespectTheCount() {
        Feature skills = proficiencies("Skills", 1L, ProficiencyCategory.SKILL, 2);
        Class entry = entry(classWith("Rogue", skills), null, 1, true);

        List<PassiveEffects.Grant> grants = ActiveFeatureResolver.pickGrants(List.of(entry), null, null, 1,
                picks(withId(10L, CharacterPick.skill(null, skills, skill(7L, "Stealth"))),
                        withId(11L, CharacterPick.skill(null, skills, skill(8L, "Acrobatics"))),
                        withId(12L, CharacterPick.skill(null, skills, skill(9L, "Sleight of Hand")))));

        assertEquals(List.of("Stealth", "Acrobatics"), grants.stream().map(g -> g.skill().getName()).toList());
        // A SKILL choice without a level grants plain proficiency.
        assertEquals(List.of(ProficencyLevel.FULL, ProficencyLevel.FULL),
                grants.stream().map(PassiveEffects.Grant::level).toList());
    }

    // ---- score increases (character creation B2a) ---------------------------

    private static CharacterPick abilityPick(long id, Feature selection, Ability ability) {
        return withId(id, CharacterPick.ability(null, selection, ability));
    }

    private static Species speciesWith(String name, Feature... features) {
        Species species = new Species();
        species.setName(name);
        species.setFeatures(new ArrayList<>(List.of(features)));
        return species;
    }

    private static CharacterFeat featRow(String name, Feature... features) {
        Feat feat = new Feat();
        feat.setName(name);
        feat.setFeatures(new ArrayList<>(List.of(features)));
        CharacterFeat row = new CharacterFeat();
        row.setFeatName(name);
        row.setFeat(feat);
        return row;
    }

    private static List<Ability> abilities(List<PassiveEffects.Increase> increases) {
        return increases.stream().map(PassiveEffects.Increase::ability).toList();
    }

    // The nested "Abilities" choice (ids 1-3) of an ASI at Fighter 4: two picks, repeats allowed.
    private static Feature asiAbilities(Feature asi) {
        Feature abilities = nest(option(asi, "Increase scores", 2L), scoreChoice("Abilities", 3L, 4, 2));
        abilities.setAllowRepeat(true);
        return abilities;
    }

    @Test
    void abilityPicksOfAnOpenChoiceAreIncreases() {
        Feature increase = scoreChoice("Ability Score Increase", 1L, 1, 2);
        Species human = speciesWith("Variant Human", increase);

        List<PassiveEffects.Increase> increases = ActiveFeatureResolver.scoreIncreases(List.of(), human, 1,
                picks(abilityPick(10L, increase, Ability.STR), abilityPick(11L, increase, Ability.DEX)), List.of());

        assertEquals(List.of(Ability.STR, Ability.DEX), abilities(increases));
        for (PassiveEffects.Increase one : increases) {
            assertEquals(1, one.amount());
            assertEquals("Variant Human", one.source().sourceName());
            assertEquals("Ability Score Increase", one.label());
            assertSame(increase, one.source().feature());
        }
    }

    // B3a: a picked spellcasting ability is an open ABILITY choice too, but no increase.
    @Test
    void spellcastingAbilityPicksOfAnOpenChoiceAreNot() {
        Feature casting = pickCount(choice("Spellcasting Ability", 1L, 1, SelectionType.ABILITY), 1, 1);
        casting.setAbilityPurpose(AbilityPurpose.SPELLCASTING);
        casting.getSelectionAbilities().addAll(List.of(Ability.INT, Ability.WIS, Ability.CHA));
        Species elf = speciesWith("High Elf", casting);

        assertTrue(ActiveFeatureResolver.scoreIncreases(List.of(), elf, 1,
                picks(abilityPick(10L, casting, Ability.WIS)), List.of()).isEmpty());
    }

    @Test
    void asiPicksAreIncreasesLabelledByTheTopFeature() {
        Feature asi = options("Ability Score Improvement", 1L, 4, 1);
        Feature abilities = asiAbilities(asi);
        Class entry = entry(classWith("Fighter", asi), null, 4, true);

        List<PassiveEffects.Increase> increases = ActiveFeatureResolver.scoreIncreases(List.of(entry), null, 4,
                picks(optionPick(10L, asi, asi.getOptions().get(0)),
                        abilityPick(11L, abilities, Ability.CON), abilityPick(12L, abilities, Ability.CON)),
                List.of());

        assertEquals(List.of(Ability.CON, Ability.CON), abilities(increases));
        for (PassiveEffects.Increase one : increases) {
            assertEquals(1, one.amount());
            assertEquals("Ability Score Improvement", one.label());
            assertEquals("Fighter", one.source().sourceName());
            assertEquals(4, one.source().levelBasis());
        }
    }

    @Test
    void asiPicksWithoutTheirOptionAreIgnored() {
        Feature asi = options("Ability Score Improvement", 1L, 4, 1);
        Feature abilities = asiAbilities(asi);
        Class entry = entry(classWith("Fighter", asi), null, 4, true);

        assertTrue(ActiveFeatureResolver.scoreIncreases(List.of(entry), null, 4,
                picks(abilityPick(11L, abilities, Ability.CON), abilityPick(12L, abilities, Ability.CON)),
                List.of()).isEmpty());
    }

    @Test
    void closedChoiceAbilityPicksAreIgnored() {
        Feature asi = options("Ability Score Improvement", 1L, 4, 1);
        Feature abilities = asiAbilities(asi);
        Class entry = entry(classWith("Fighter", asi), null, 3, true);

        assertTrue(ActiveFeatureResolver.scoreIncreases(List.of(entry), null, 3,
                picks(optionPick(10L, asi, asi.getOptions().get(0)),
                        abilityPick(11L, abilities, Ability.CON), abilityPick(12L, abilities, Ability.CON)),
                List.of()).isEmpty());
    }

    @Test
    void surplusAbilityPicksAreIgnored() {
        Feature increase = scoreChoice("Ability Score Increase", 1L, 1, 2);

        // Handed over out of order: the pick's id decides.
        List<PassiveEffects.Increase> increases = ActiveFeatureResolver.scoreIncreases(List.of(),
                speciesWith("Variant Human", increase), 1,
                picks(abilityPick(12L, increase, Ability.CON), abilityPick(10L, increase, Ability.STR),
                        abilityPick(11L, increase, Ability.DEX)),
                List.of());

        assertEquals(List.of(Ability.STR, Ability.DEX), abilities(increases));
    }

    @Test
    void thirdRepeatIsIgnored() {
        Feature increase = scoreChoice("Ability Score Increase", 1L, 1, 3);
        increase.setAllowRepeat(true);

        List<PassiveEffects.Increase> increases = ActiveFeatureResolver.scoreIncreases(List.of(),
                speciesWith("Odd", increase), 1,
                picks(abilityPick(10L, increase, Ability.STR), abilityPick(11L, increase, Ability.STR),
                        abilityPick(12L, increase, Ability.STR)),
                List.of());

        assertEquals(List.of(Ability.STR, Ability.STR), abilities(increases));
    }

    @Test
    void repeatWithoutAllowRepeatCountsOnce() {
        Feature increase = scoreChoice("Ability Score Increase", 1L, 1, 2);

        List<PassiveEffects.Increase> increases = ActiveFeatureResolver.scoreIncreases(List.of(),
                speciesWith("Variant Human", increase), 1,
                picks(abilityPick(10L, increase, Ability.STR), abilityPick(11L, increase, Ability.STR)), List.of());

        assertEquals(List.of(Ability.STR), abilities(increases));
    }

    @Test
    void featPlusOnePicksAreIncreases() {
        Feature ability = scoreChoice("Ability", 1L, 1, 1);
        CharacterFeat row = featRow("Resilient", ability);
        featAbilityPick(row, ability, Ability.CON);

        List<PassiveEffects.Increase> increases = ActiveFeatureResolver.scoreIncreases(List.of(), null, 1,
                PickIndex.EMPTY, List.of(row));

        assertEquals(1, increases.size());
        PassiveEffects.Increase one = increases.get(0);
        assertEquals(Ability.CON, one.ability());
        assertEquals(1, one.amount());
        assertEquals("Resilient", one.source().sourceName());
        assertEquals("Resilient", one.label());
        assertSame(ability, one.source().feature());
        assertEquals(increases.size(), ActiveFeatureResolver.featScoreIncreases(List.of(row)).size());
    }

    @Test
    void featPicksBeyondTheCountAndUnlinkedRowsAreIgnored() {
        Feature ability = scoreChoice("Ability", 1L, 1, 1);
        CharacterFeat row = featRow("Resilient", ability);
        featAbilityPick(row, ability, Ability.CON);
        featAbilityPick(row, ability, Ability.WIS);
        CharacterFeat unlinked = new CharacterFeat();
        unlinked.setFeatName("Homebrew");

        assertEquals(List.of(Ability.CON),
                abilities(ActiveFeatureResolver.featScoreIncreases(List.of(unlinked, row))));
    }

    @Test
    void spellcastingAbilityPicksOfFeatsAreNot() {
        Feature ability = pickCount(choice("Spellcasting Ability", 1L, 1, SelectionType.ABILITY), 1, 1);
        ability.setAbilityPurpose(AbilityPurpose.SPELLCASTING);
        CharacterFeat row = featRow("Magic Initiate", ability);
        featAbilityPick(row, ability, Ability.WIS);

        assertTrue(ActiveFeatureResolver.featScoreIncreases(List.of(row)).isEmpty());
    }

    // ---- active feats and feat picks (character creation B2b) ----------------

    // F4: a feat on a closed choice gives neither its granted parts nor its "+1".
    @Test
    void featOnAClosedChoiceIsNotActive() {
        Feature asi = options("Ability Score Improvement", 1L, 4, 1);
        Feature featChoice = featChoice(option(asi, "Feat", 2L), 3L, 4);
        Feature ability = scoreChoice("Ability", 10L, 1, 1);
        CharacterFeat row = featRow("Resilient", feature("Resilient part", 1, FeatureKind.GRANTED), ability);
        featAbilityPick(row, ability, Ability.CON);
        row.setChoiceFeature(featChoice);
        PickIndex picks = picks(optionPick(20L, asi, asi.getOptions().get(0)));

        // Fighter 3: the ASI is not reached.
        List<Class> closed = List.of(entry(classWith("Fighter", asi), null, 3, true));
        List<CharacterFeat> none = CharacterChoices.activeFeats(List.of(row), closed, null, 3, picks);
        assertTrue(ActiveFeatureResolver.resolve(closed, null, null, none, picks).isEmpty());
        assertTrue(ActiveFeatureResolver.scoreIncreases(closed, null, 3, picks, none).isEmpty());

        // Fighter 4: the same row counts.
        List<Class> open = List.of(entry(classWith("Fighter", asi), null, 4, true));
        List<CharacterFeat> active = CharacterChoices.activeFeats(List.of(row), open, null, 4, picks);
        assertEquals(List.of("Feat", "Resilient part"), names(ActiveFeatureResolver.resolve(open, null, null, active, picks)));
        assertEquals(List.of(Ability.CON),
                abilities(ActiveFeatureResolver.scoreIncreases(open, null, 4, picks, active)));
    }

    // Skilled: any combination of skills and tools.
    private static Feature skilledChoice(int picks) {
        Feature selection = proficiencies("Proficiencies", 1L, ProficiencyCategory.SKILL, picks);
        selection.setSecondProficiencyCategory(ProficiencyCategory.TOOL);
        return selection;
    }

    @Test
    void featSkillPickIsAGrant() {
        Feature selection = skilledChoice(3);
        CharacterFeat row = featRow("Skilled", selection);
        SkillDefinition stealth = skill(7L, "Stealth");
        featSkillPick(row, selection, stealth);

        List<PassiveEffects.Grant> grants = ActiveFeatureResolver.featPickGrants(List.of(row));

        assertEquals(1, grants.size());
        PassiveEffects.Grant grant = grants.get(0);
        assertEquals(ProficiencyCategory.SKILL, grant.category());
        assertSame(stealth, grant.skill());
        assertEquals(ProficencyLevel.FULL, grant.level());
        assertNull(grant.value());
        assertSame(selection, grant.source().feature());
        assertEquals("Skilled", grant.source().sourceName());
    }

    @Test
    void featToolPickOfATwoCategoryChoiceIsAToolGrant() {
        Feature selection = skilledChoice(3);
        CharacterFeat row = featRow("Skilled", selection);
        featValuePick(row, selection, "LUTE");

        List<PassiveEffects.Grant> grants = ActiveFeatureResolver.featPickGrants(List.of(row));

        assertEquals(1, grants.size());
        assertEquals(ProficiencyCategory.TOOL, grants.get(0).category());
        assertEquals("LUTE", grants.get(0).value());
        assertNull(grants.get(0).skill());
        assertNull(grants.get(0).level());
    }

    @Test
    void featLanguageAndWeaponPicksAreGrants() {
        Feature languages = proficiencies("Languages", 1L, ProficiencyCategory.LANGUAGE, 3);
        CharacterFeat linguist = featRow("Linguist", languages);
        featValuePick(linguist, languages, "DWARVISH");
        // Not a language: never throws, grants nothing.
        featValuePick(linguist, languages, "KLINGON");
        Feature weapons = proficiencies("Weapons", 2L, ProficiencyCategory.WEAPON, 4);
        CharacterFeat weaponMaster = featRow("Weapon Master", weapons);
        featValuePick(weaponMaster, weapons, "DAGGER");
        CharacterFeat unlinked = new CharacterFeat();
        unlinked.setFeatName("Homebrew");

        List<PassiveEffects.Grant> grants = ActiveFeatureResolver.featPickGrants(
                List.of(unlinked, linguist, weaponMaster));

        assertEquals(List.of(ProficiencyCategory.LANGUAGE, ProficiencyCategory.WEAPON),
                grants.stream().map(PassiveEffects.Grant::category).toList());
        assertEquals(List.of("DWARVISH", "DAGGER"), grants.stream().map(PassiveEffects.Grant::value).toList());
        assertEquals(List.of("Linguist", "Weapon Master"), grants.stream().map(g -> g.source().sourceName()).toList());
    }

    @Test
    void featPicksBeyondTheCountAreIgnored() {
        Feature selection = skilledChoice(2);
        CharacterFeat row = featRow("Skilled", selection);
        featSkillPick(row, selection, skill(7L, "Stealth"));
        featValuePick(row, selection, "LUTE");
        featSkillPick(row, selection, skill(8L, "Acrobatics"));

        List<PassiveEffects.Grant> grants = ActiveFeatureResolver.featPickGrants(List.of(row));

        assertEquals(List.of(ProficiencyCategory.SKILL, ProficiencyCategory.TOOL),
                grants.stream().map(PassiveEffects.Grant::category).toList());
    }

    // B2b final review: a skill pick grants the choice's level, as for class picks.
    @Test
    void featSkillChoiceWithExpertiseGrantsExpertise() {
        Feature expertise = proficiencies("Expertise", 1L, ProficiencyCategory.SKILL, 1);
        expertise.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        expertise.setRequiresProficiency(true);
        CharacterFeat row = featRow("Skill Expert", expertise);
        featSkillPick(row, expertise, skill(7L, "Stealth"));

        List<PassiveEffects.Grant> grants = ActiveFeatureResolver.featPickGrants(List.of(row));

        assertEquals(1, grants.size());
        assertEquals(ProficencyLevel.EXPERTISE, grants.get(0).level());
    }

    // F8
    @Test
    void resilientPickGivesTheSaveProficiency() {
        Feature ability = scoreChoice("Ability", 1L, 1, 1);
        ability.setGrantsSavingThrow(true);
        CharacterFeat row = featRow("Resilient", ability);
        featAbilityPick(row, ability, Ability.CON);
        // Beyond the count.
        featAbilityPick(row, ability, Ability.WIS);

        assertEquals(Set.of(Ability.CON), ActiveFeatureResolver.featSaveProficiencies(List.of(row)));
    }

    @Test
    void nonFlaggedAbilityChoiceGivesNone() {
        Feature ability = scoreChoice("Ability", 1L, 1, 1);
        CharacterFeat plusOne = featRow("Athlete", ability);
        featAbilityPick(plusOne, ability, Ability.STR);
        CharacterFeat unlinked = new CharacterFeat();
        unlinked.setFeatName("Homebrew");

        assertTrue(ActiveFeatureResolver.featSaveProficiencies(List.of(unlinked, plusOne)).isEmpty());
    }

    @Test
    void noPicksNoIncreases() {
        Feature increase = scoreChoice("Ability Score Increase", 1L, 1, 2);
        Class entry = entry(classWith("Fighter", options("Ability Score Improvement", 2L, 4, 1)), null, 4, true);

        assertTrue(ActiveFeatureResolver.scoreIncreases(List.of(entry), speciesWith("Variant Human", increase), 4,
                PickIndex.EMPTY, List.of()).isEmpty());
    }
}
