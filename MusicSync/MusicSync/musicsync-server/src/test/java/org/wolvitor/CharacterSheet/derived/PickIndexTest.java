package org.wolvitor.CharacterSheet.derived;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.dtos.CharacterSheet.PickDraftDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.choice;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.option;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.skillDefinition;

class PickIndexTest {

    private static CharacterPick saved(CharacterPick pick, Long id) {
        pick.setId(id);
        return pick;
    }

    private static PickDraftDTO draft(Long featureId, List<Long> optionIds, List<String> values, List<Long> skillIds) {
        PickDraftDTO dto = new PickDraftDTO();
        dto.setFeatureId(featureId);
        dto.setOptionIds(optionIds);
        dto.setValues(values);
        dto.setSkillIds(skillIds);
        return dto;
    }

    @Test
    void entityPicksComeOutInIdOrder() {
        Character c = new Character();
        Feature selection = choice("Style", 1L, 1, SelectionType.OPTIONS);
        Feature a = option(selection, "A", 2L);
        Feature b = option(selection, "B", 3L);
        Feature other = choice("Skills", 4L, 1, SelectionType.PROFICIENCY);
        SkillDefinition stealth = skillDefinition("Stealth", Ability.DEX);
        stealth.setId(9L);

        List<CharacterPick> picks = new ArrayList<>(List.of(
                saved(CharacterPick.option(c, selection, b), 30L),
                saved(CharacterPick.value(c, other, "Longsword"), 20L),
                saved(CharacterPick.option(c, selection, a), 10L),
                CharacterPick.skill(c, other, stealth)));
        PickIndex index = PickIndex.of(picks);

        assertEquals(List.of(2L, 3L), index.optionIds(1L));
        assertEquals(List.of("Longsword"), index.values(4L));
        assertEquals(List.of(9L), index.skillIds(4L));
        assertEquals(stealth, index.skill(9L));
        assertEquals(List.of(1L, 4L), List.copyOf(index.selectionIds()));
        assertTrue(index.hasOptions(1L));
        assertFalse(index.hasOptions(4L));
        assertTrue(index.hasProficiencies());
    }

    @Test
    void draftEntriesOfTheSameFeatureMergeInOrder() {
        PickIndex index = PickIndex.ofDraft(List.of(
                draft(1L, List.of(5L), List.of("a"), List.of(7L)),
                draft(2L, List.of(6L), List.of(), List.of()),
                draft(1L, List.of(8L), List.of("b"), List.of(9L))));

        assertEquals(List.of(5L, 8L), index.optionIds(1L));
        assertEquals(List.of("a", "b"), index.values(1L));
        assertEquals(List.of(7L, 9L), index.skillIds(1L));
        assertEquals(List.of(6L), index.optionIds(2L));
        assertEquals(List.of(1L, 2L), List.copyOf(index.selectionIds()));
        assertNull(index.skill(7L));
    }

    // B2a P9: repeats are kept, in id order.
    @Test
    void abilityPicksKeepOrderAndRepeats() {
        Character c = new Character();
        Feature asi = choice("Scores", 1L, 4, SelectionType.ABILITY);

        PickIndex index = PickIndex.of(List.of(
                saved(CharacterPick.ability(c, asi, Ability.CON), 20L),
                saved(CharacterPick.ability(c, asi, Ability.STR), 10L),
                saved(CharacterPick.ability(c, asi, Ability.STR), 30L)));

        assertEquals(List.of("STR", "CON", "STR"), index.abilities(1L));
        assertEquals(List.of(1L), List.copyOf(index.selectionIds()));
        assertTrue(index.hasAbilities());
    }

    @Test
    void draftAbilitiesAreMerged() {
        PickDraftDTO first = draft(1L, List.of(), List.of(), List.of());
        first.setAbilities(List.of("STR", "STR"));
        PickDraftDTO other = draft(2L, List.of(), List.of(), List.of());
        PickDraftDTO second = draft(1L, List.of(), List.of(), List.of());
        second.setAbilities(List.of("CON"));

        PickIndex index = PickIndex.ofDraft(List.of(first, other, second));

        assertEquals(List.of("STR", "STR", "CON"), index.abilities(1L));
        assertEquals(List.of(), index.abilities(2L));
        assertTrue(index.hasAbilities());
    }

    @Test
    void abilitiesOnlySelectionIsListed() {
        PickDraftDTO only = draft(5L, List.of(), List.of(), List.of());
        only.setAbilities(List.of("DEX"));

        assertEquals(List.of(5L), List.copyOf(PickIndex.ofDraft(List.of(only)).selectionIds()));
    }

    @Test
    void hasAbilitiesIsFalseWithoutThem() {
        assertFalse(PickIndex.EMPTY.hasAbilities());
        assertEquals(List.of(), PickIndex.EMPTY.abilities(1L));
        PickDraftDTO nullAbilities = draft(1L, List.of(7L), List.of(), List.of());
        nullAbilities.setAbilities(null);
        assertFalse(PickIndex.ofDraft(List.of(nullAbilities)).hasAbilities());
        assertFalse(PickIndex.ofDraft(List.of(draft(1L, List.of(7L), List.of(), List.of()))).hasAbilities());
    }

    // B3a: spell picks, in pick order.
    @Test
    void spellPicksAreIndexed() {
        Character c = new Character();
        Feature cantrips = choice("Cantrips", 1L, 1, SelectionType.SPELLS);
        Spell fireBolt = new Spell();
        fireBolt.setId(7L);
        Spell light = new Spell();
        light.setId(8L);

        PickIndex stored = PickIndex.of(List.of(
                saved(CharacterPick.spell(c, cantrips, light), 20L),
                saved(CharacterPick.spell(c, cantrips, fireBolt), 10L)));

        assertEquals(List.of(7L, 8L), stored.spellIds(1L));
        assertEquals(List.of(1L), List.copyOf(stored.selectionIds()));
        assertTrue(stored.hasSpells());

        PickDraftDTO first = draft(1L, List.of(), List.of(), List.of());
        first.setSpellIds(List.of(7L));
        PickDraftDTO second = draft(1L, List.of(), List.of(), List.of());
        second.setSpellIds(List.of(8L, 7L));
        PickIndex drafted = PickIndex.ofDraft(List.of(first, second));

        assertEquals(List.of(7L, 8L, 7L), drafted.spellIds(1L));
        assertEquals(List.of(), drafted.spellIds(2L));
        assertTrue(drafted.hasSpells());
    }

    @Test
    void hasSpellsIsFalseWithoutThem() {
        assertFalse(PickIndex.EMPTY.hasSpells());
        assertEquals(List.of(), PickIndex.EMPTY.spellIds(1L));
        PickDraftDTO nullSpells = draft(1L, List.of(7L), List.of(), List.of());
        nullSpells.setSpellIds(null);
        assertFalse(PickIndex.ofDraft(List.of(nullSpells)).hasSpells());
    }

    @Test
    void nullListsAreEmpty() {
        assertTrue(PickIndex.ofDraft(null).selectionIds().isEmpty());
        PickIndex index = PickIndex.ofDraft(List.of(draft(1L, null, null, null)));
        assertEquals(List.of(), index.optionIds(1L));
        assertEquals(List.of(), index.values(1L));
        assertEquals(List.of(), index.skillIds(1L));
        assertFalse(index.hasProficiencies());
    }

    @Test
    void emptyAnswersEmptyLists() {
        assertEquals(List.of(), PickIndex.EMPTY.optionIds(1L));
        assertEquals(List.of(), PickIndex.EMPTY.values(1L));
        assertEquals(List.of(), PickIndex.EMPTY.skillIds(1L));
        assertFalse(PickIndex.EMPTY.hasOptions(1L));
        assertFalse(PickIndex.EMPTY.hasProficiencies());
        assertEquals(Set.of(), PickIndex.EMPTY.selectionIds());
    }
}
