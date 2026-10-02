package org.wolvitor.CharacterSheet.derived;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.characterClass;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.choice;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.option;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.pickCount;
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
                List.of(entry(cleric(), subclass, 3, true)), species, List.of(row), PickIndex.EMPTY);

        assertEquals(List.of("Cleric L1", "Sub L1", "Species L1", "Feat part"),
                result.stream().map(a -> a.feature().getName()).toList());
        assertEquals(List.of("Cleric", "Cleric", "Elf", "Alert"),
                result.stream().map(ActiveFeature::sourceName).toList());
        assertEquals(List.of(3, 3, 3, 3), result.stream().map(ActiveFeature::levelBasis).toList());
        assertEquals(List.of(true, true, false, false), result.stream().map(ActiveFeature::fromFirstClass).toList());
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
        assertTrue(ActiveFeatureResolver.resolve(List.of(unlinked), null, List.of(), PickIndex.EMPTY).isEmpty());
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
                List.of(entry(classWith("Fighter", style), null, 1, true)), null, List.of(),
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
                List.of(entry(fighter, null, 1, true)), null, List.of(), picks(optionPick(10L, style, defense)));

        assertEquals(List.of("Second Wind", "Defense"), names(result));
    }

    @Test
    void noPicksMeansGrantedOnly() {
        Feature style = options("Fighting Style", 1L, 1, 1);
        option(style, "Defense", 2L);
        CharacterClass fighter = classWith("Fighter", feature("Second Wind", 1, FeatureKind.GRANTED), style);

        List<ActiveFeature> result = ActiveFeatureResolver.resolve(
                List.of(entry(fighter, null, 1, true)), null, List.of(), PickIndex.EMPTY);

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
                List.of(entry(classWith("Fighter", outer), null, 1, true)), null, List.of(),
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
                List.of(entry(classWith("Fighter", outer), null, 1, true)), null, List.of(),
                picks(optionPick(11L, inner, b)));

        assertTrue(result.isEmpty());
    }

    @Test
    void closedChoiceIsIgnored() {
        Feature style = options("Fighting Style", 1L, 3, 1);
        Feature defense = option(style, "Defense", 2L);

        List<ActiveFeature> result = ActiveFeatureResolver.resolve(
                List.of(entry(classWith("Fighter", style), null, 2, true)), null, List.of(),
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
                List.of(entry(fighter, null, 1, false)), null, List.of(), picks).isEmpty());
        assertEquals(List.of("Defense"), names(ActiveFeatureResolver.resolve(
                List.of(entry(fighter, null, 1, true)), null, List.of(), picks)));
    }

    @Test
    void surplusPicksAreIgnored() {
        Feature style = options("Fighting Style", 1L, 1, 1);
        Feature defense = option(style, "Defense", 2L);
        Feature dueling = option(style, "Dueling", 3L);

        // Handed over newest first: the pick's id decides, not the list order.
        List<ActiveFeature> result = ActiveFeatureResolver.resolve(
                List.of(entry(classWith("Fighter", style), null, 1, true)), null, List.of(),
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
                List.of(entry(classWith("Fighter"), champion, 3, true)), species, List.of(),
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

        List<PassiveEffects.Grant> grants = ActiveFeatureResolver.pickGrants(List.of(entry), null, 3,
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

        List<PassiveEffects.Grant> grants = ActiveFeatureResolver.pickGrants(List.of(entry), null, 1,
                picks(withId(10L, CharacterPick.skill(null, skills, skill(7L, "Stealth"))),
                        withId(11L, CharacterPick.skill(null, skills, skill(8L, "Acrobatics"))),
                        withId(12L, CharacterPick.skill(null, skills, skill(9L, "Sleight of Hand")))));

        assertEquals(List.of("Stealth", "Acrobatics"), grants.stream().map(g -> g.skill().getName()).toList());
        // A SKILL choice without a level grants plain proficiency.
        assertEquals(List.of(ProficencyLevel.FULL, ProficencyLevel.FULL),
                grants.stream().map(PassiveEffects.Grant::level).toList());
    }
}
