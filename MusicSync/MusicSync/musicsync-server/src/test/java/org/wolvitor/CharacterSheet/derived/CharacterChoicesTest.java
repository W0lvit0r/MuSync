package org.wolvitor.CharacterSheet.derived;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.derived.CharacterChoices.OpenChoice;
import org.wolvitor.CharacterSheet.derived.CharacterChoices.Owner;
import org.wolvitor.CharacterSheet.derived.CharacterChoices.Source;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.dtos.CharacterSheet.PickDraftDTO;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.ProficiencyEffect;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.SelectionType;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.characterClass;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.choice;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.entry;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.feat;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.feature;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.grants;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.option;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.pickCount;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.skill;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.skillDefinition;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.skillGrant;

class CharacterChoicesTest {

    private static Source classSource(Feature feature, int level, boolean first) {
        return new Source(Owner.CLASS, "Class", List.of(feature), level, first);
    }

    private static PickIndex picksOf(Long selectionId, Long... optionIds) {
        PickDraftDTO draft = new PickDraftDTO();
        draft.setFeatureId(selectionId);
        draft.setOptionIds(List.of(optionIds));
        return PickIndex.ofDraft(List.of(draft));
    }

    private static List<String> names(List<OpenChoice> open) {
        return open.stream().map(c -> c.selection().getName()).toList();
    }

    @Test
    void picksAtUsesTheHighestReachedRow() {
        Feature selection = choice("Fighting Style", 1L, 1, SelectionType.OPTIONS);
        pickCount(selection, 2, 2);
        pickCount(selection, 7, 3);
        assertEquals(0, CharacterChoices.picksAt(selection, 1));
        assertEquals(2, CharacterChoices.picksAt(selection, 2));
        assertEquals(2, CharacterChoices.picksAt(selection, 6));
        assertEquals(3, CharacterChoices.picksAt(selection, 7));
        assertEquals(3, CharacterChoices.picksAt(selection, 20));
    }

    @Test
    void scopeFirstClass() {
        Feature selection = choice("Skills", 1L, 1, SelectionType.PROFICIENCY);
        selection.setClassScope(ClassScope.FIRST_CLASS);
        assertTrue(CharacterChoices.scopeMatches(selection, classSource(selection, 1, true)));
        assertFalse(CharacterChoices.scopeMatches(selection, classSource(selection, 1, false)));
    }

    @Test
    void scopeMulticlass() {
        Feature selection = choice("Skills", 1L, 1, SelectionType.PROFICIENCY);
        selection.setClassScope(ClassScope.MULTICLASS);
        assertFalse(CharacterChoices.scopeMatches(selection, classSource(selection, 1, true)));
        assertTrue(CharacterChoices.scopeMatches(selection, classSource(selection, 1, false)));
    }

    @Test
    void scopeIgnoredOnSpecies() {
        Feature selection = choice("Skills", 1L, 1, SelectionType.PROFICIENCY);
        selection.setClassScope(ClassScope.FIRST_CLASS);
        Source species = new Source(Owner.SPECIES, "Human", List.of(selection), 3, false);
        assertTrue(CharacterChoices.scopeMatches(selection, species));
    }

    @Test
    void abilityFeatSpellsAreNotPickable() {
        assertFalse(CharacterChoices.pickable(choice("A", 1L, 1, SelectionType.ABILITY)));
        assertFalse(CharacterChoices.pickable(choice("F", 2L, 1, SelectionType.FEAT)));
        assertFalse(CharacterChoices.pickable(choice("S", 3L, 1, SelectionType.SPELLS)));
    }

    @Test
    void choiceOfOnlyLaterOptionsIsDeferred() {
        Feature later = choice("Later", 1L, 4, SelectionType.OPTIONS);
        Feature feat = option(later, "Feat", 2L);
        Feature spells = option(later, "Spells", 3L);
        feat.getOptions().add(choice("Feat", 4L, 4, SelectionType.FEAT));
        spells.getOptions().add(choice("Spells", 5L, 4, SelectionType.SPELLS));
        assertFalse(CharacterChoices.pickable(later));
    }

    private static Feature abilityChoice(String name, long id, AbilityPurpose purpose) {
        Feature feature = choice(name, id, 4, SelectionType.ABILITY);
        feature.setAbilityPurpose(purpose);
        return feature;
    }

    @Test
    void scoreIncreaseAbilityChoiceIsPickable() {
        assertTrue(CharacterChoices.pickable(abilityChoice("Scores", 1L, AbilityPurpose.SCORE_INCREASE)));
    }

    @Test
    void spellcastingAbilityChoiceIsNot() {
        assertFalse(CharacterChoices.pickable(abilityChoice("Casting", 1L, AbilityPurpose.SPELLCASTING)));
    }

    // The real Ability Score Improvement shape: "Ability Score Increase" nests
    // the ability choice, "Feat" nests a feat choice.
    private static Feature asi() {
        Feature asi = choice("Ability Score Improvement", 1L, 4, SelectionType.OPTIONS);
        pickCount(asi, 4, 1);
        Feature scores = option(asi, "Ability Score Increase", 2L);
        Feature feat = option(asi, "Feat", 3L);
        Feature abilities = abilityChoice("Abilities", 4L, AbilityPurpose.SCORE_INCREASE);
        pickCount(abilities, 4, 2);
        scores.getOptions().add(abilities);
        Feature featChoice = choice("Feat", 5L, 4, SelectionType.FEAT);
        pickCount(featChoice, 4, 1);
        feat.getOptions().add(featChoice);
        return asi;
    }

    @Test
    void asiIsPickable() {
        assertTrue(CharacterChoices.pickable(asi()));
    }

    @Test
    void asiAbilityChoiceOpensWhenScoresOptionIsPicked() {
        List<OpenChoice> open = CharacterChoices.open(List.of(classSource(asi(), 4, true)), picksOf(1L, 2L));

        assertEquals(List.of("Ability Score Improvement", "Abilities"), names(open));
        assertEquals(2, open.get(1).allowed());
    }

    @Test
    void asiFeatChoiceStaysClosed() {
        assertEquals(List.of("Ability Score Improvement"),
                names(CharacterChoices.open(List.of(classSource(asi(), 4, true)), picksOf(1L, 3L))));
    }

    @Test
    void optionsWithOneSpellNestIsPickable() {
        Feature boon = choice("Pact Boon", 1L, 3, SelectionType.OPTIONS);
        option(boon, "Blade", 2L);
        option(boon, "Chain", 3L);
        Feature tome = option(boon, "Tome", 4L);
        tome.getOptions().add(choice("Cantrips", 5L, 3, SelectionType.SPELLS));
        assertTrue(CharacterChoices.pickable(boon));
    }

    @Test
    void openListsReachedChoicesOnly() {
        CharacterClass cls = characterClass("Fighter");
        Feature early = choice("Early", 1L, 1, SelectionType.OPTIONS);
        pickCount(early, 1, 2);
        Feature late = choice("Late", 2L, 3, SelectionType.OPTIONS);
        pickCount(late, 3, 1);
        cls.getFeatures().add(early);
        cls.getFeatures().add(late);
        Class entry = entry(new Character(), cls, 2, true);

        List<OpenChoice> open = CharacterChoices.open(CharacterChoices.entrySources(entry), PickIndex.EMPTY);

        assertEquals(List.of("Early"), names(open));
        assertEquals(2, open.get(0).allowed());
    }

    @Test
    void openSkipsScopeMismatch() {
        CharacterClass cls = characterClass("Rogue");
        Feature skills = choice("Skills", 1L, 1, SelectionType.PROFICIENCY);
        skills.setClassScope(ClassScope.FIRST_CLASS);
        pickCount(skills, 1, 2);
        cls.getFeatures().add(skills);
        Class entry = entry(new Character(), cls, 1, false);

        assertTrue(CharacterChoices.open(CharacterChoices.entrySources(entry), PickIndex.EMPTY).isEmpty());
    }

    @Test
    void openIncludesSubclassAndSpecies() {
        CharacterClass cls = characterClass("Fighter");
        cls.getFeatures().add(pickCount(choice("Class choice", 1L, 1, SelectionType.OPTIONS), 1, 1));
        Subclass subclass = new Subclass();
        subclass.setName("Champion");
        subclass.getFeatures().add(pickCount(choice("Subclass choice", 2L, 1, SelectionType.OPTIONS), 1, 1));
        Species species = new Species();
        species.setName("Human");
        species.setFeatures(new java.util.ArrayList<>(List.of(
                pickCount(choice("Species choice", 3L, 1, SelectionType.PROFICIENCY), 1, 2))));
        Character c = new Character();
        Class entry = entry(c, cls, 3, true);
        entry.setLinkedSubclass(subclass);

        List<Source> sources = CharacterChoices.sources(List.of(entry), species, 5);
        List<OpenChoice> open = CharacterChoices.open(sources, PickIndex.EMPTY);

        assertEquals(List.of("Class choice", "Subclass choice", "Species choice"), names(open));
        assertEquals(Owner.SPECIES, open.get(2).source().owner());
        assertEquals(5, open.get(2).source().levelBasis());
    }

    @Test
    void nestedChoiceOpensWhenItsOptionIsPicked() {
        Feature parent = choice("Parent", 1L, 1, SelectionType.OPTIONS);
        pickCount(parent, 1, 1);
        Feature picked = option(parent, "Picked", 2L);
        option(parent, "Other", 3L);
        Feature nested = choice("Nested", 4L, 1, SelectionType.PROFICIENCY);
        pickCount(nested, 1, 1);
        picked.getOptions().add(nested);
        Source source = classSource(parent, 1, true);

        assertEquals(List.of("Parent"), names(CharacterChoices.open(List.of(source), PickIndex.EMPTY)));
        assertEquals(List.of("Parent"), names(CharacterChoices.open(List.of(source), picksOf(1L, 3L))));
        assertEquals(List.of("Parent", "Nested"), names(CharacterChoices.open(List.of(source), picksOf(1L, 2L))));
    }

    @Test
    void nestedAbilityChoiceStaysClosed() {
        Feature parent = choice("Parent", 1L, 1, SelectionType.OPTIONS);
        pickCount(parent, 1, 1);
        Feature picked = option(parent, "Picked", 2L);
        option(parent, "Other", 3L);
        Feature nested = choice("Nested", 4L, 1, SelectionType.ABILITY);
        pickCount(nested, 1, 1);
        picked.getOptions().add(nested);

        List<OpenChoice> open = CharacterChoices.open(List.of(classSource(parent, 1, true)), picksOf(1L, 2L));

        assertEquals(List.of("Parent"), names(open));
    }

    @Test
    void surplusOptionsAreIgnored() {
        Feature selection = choice("Style", 1L, 1, SelectionType.OPTIONS);
        pickCount(selection, 1, 1);
        Feature a = option(selection, "A", 2L);
        option(selection, "B", 3L);
        OpenChoice choice = new OpenChoice(selection, classSource(selection, 1, true), 1);

        assertEquals(List.of(a), CharacterChoices.pickedOptions(choice, picksOf(1L, 2L, 3L)));
    }

    @Test
    void foreignOptionIdsAreIgnored() {
        Feature selection = choice("Style", 1L, 1, SelectionType.OPTIONS);
        option(selection, "A", 2L);
        Feature other = choice("Other", 5L, 1, SelectionType.OPTIONS);
        option(other, "Foreign", 6L);
        OpenChoice choice = new OpenChoice(selection, classSource(selection, 1, true), 1);

        assertTrue(CharacterChoices.pickedOptions(choice, picksOf(1L, 6L)).isEmpty());
    }

    @Test
    void unlinkedOrLevellessEntriesHaveNoSources() {
        Character c = new Character();
        Class unlinked = entry(c, null, 3, true);
        Class levelless = entry(c, characterClass("Fighter"), null, false);

        assertTrue(CharacterChoices.sources(List.of(unlinked, levelless), null, 3).isEmpty());
    }

    private static SkillDefinition skillWithId(long id, String name) {
        SkillDefinition def = skillDefinition(name, Ability.DEX);
        def.setId(id);
        return def;
    }

    // P3
    @Test
    void proficientBaselineIsStoredProficiencyPlusFeatGrants() {
        Character c = new Character();
        skill(c, skillWithId(1L, "Athletics"), ProficencyLevel.FULL);
        skill(c, skillWithId(2L, "Stealth"), ProficencyLevel.EXPERTISE);
        skill(c, skillWithId(3L, "History"), ProficencyLevel.HALF);
        skill(c, skillWithId(4L, "Insight"), ProficencyLevel.NONE);
        feat(c, "Skilled", feature("Skilled", 1,
                grants("Skilled", skillGrant(skillWithId(5L, "Arcana"), ProficencyLevel.FULL))));

        assertEquals(Set.of(1L, 2L, 5L), CharacterChoices.proficientBaseline(c));
    }

    @Test
    void grantedSkillIdsCoverTheActiveFeatures() {
        Feature reached = feature("Reached", 1, grants("Reached", skillGrant(skillWithId(1L, "Athletics"), ProficencyLevel.FULL)));
        Feature later = feature("Later", 5, grants("Later", skillGrant(skillWithId(2L, "Stealth"), ProficencyLevel.FULL)));
        Feature selection = choice("Style", 10L, 1, SelectionType.OPTIONS);
        pickCount(selection, 1, 1);
        Feature picked = option(selection, "Picked", 11L);
        picked.setPassives(List.of(grants("Picked", skillGrant(skillWithId(3L, "History"), ProficencyLevel.FULL))));
        Feature unpicked = option(selection, "Unpicked", 12L);
        unpicked.setPassives(List.of(grants("Unpicked", skillGrant(skillWithId(4L, "Insight"), ProficencyLevel.FULL))));
        Source source = new Source(Owner.CLASS, "Class", List.of(reached, later, selection), 1, true);

        assertEquals(Set.of(1L, 3L), CharacterChoices.grantedSkillIds(List.of(source), picksOf(10L, 11L)));
    }

    @Test
    void firstClassOnlySkillGrantsNeedTheFirstClass() {
        ProficiencyEffect grant = skillGrant(skillWithId(1L, "Athletics"), ProficencyLevel.FULL);
        grant.setFirstClassOnly(true);
        Feature feature = feature("Proficiencies", 1, grants("Proficiencies", grant));

        assertEquals(Set.of(1L), CharacterChoices.grantedSkillIds(List.of(classSource(feature, 1, true)), PickIndex.EMPTY));
        assertTrue(CharacterChoices.grantedSkillIds(List.of(classSource(feature, 1, false)), PickIndex.EMPTY).isEmpty());
    }
}
