package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.wolvitor.CharacterSheet.derived.DerivedSheet;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellList;
import org.wolvitor.Spells.services.ClassSpellLists;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Character creation B3b: the one answer to "what may this class entry
// choose" -- its list, its highest spell level, its numbers. The entries
// here are TRANSIENT on purpose (no id, no character): the draft validator
// asks before anything is saved.
@DataJpaTest
@Import({ClassSpellRules.class, ClassSpellLists.class, SpellBudgetCalculator.class,
        SpellSlotCalculator.class, CasterProgressionResolver.class})
class ClassSpellRulesTest {

    private static final long CAMPAIGN = 71L;

    @Autowired private TestEntityManager entityManager;
    @Autowired private ClassSpellRules rules;

    private final SheetCalculator sheetCalculator = new SheetCalculator();

    // A global class: its source key is its lower-cased name, as seeded.
    private CharacterClass global(String name, CasterProgression progression, Ability ability) {
        CharacterClass cls = new CharacterClass(null, null, name, new ArrayList<>());
        cls.setSourceKey(name.toLowerCase());
        cls.setCasterProgression(progression);
        cls.setSpellcastingAbility(ability);
        entityManager.persist(cls);
        return cls;
    }

    private CharacterClass homebrew(String name, CasterProgression progression, Ability ability,
                                    CharacterClass replaces) {
        CharacterClass cls = new CharacterClass(null, CAMPAIGN, name, new ArrayList<>());
        cls.setCasterProgression(progression);
        cls.setSpellcastingAbility(ability);
        cls.setReplacesClass(replaces);
        entityManager.persist(cls);
        return cls;
    }

    private Subclass subclass(CharacterClass parent, String name, CasterProgression progression,
                              CharacterClass listClass) {
        Subclass subclass = new Subclass(null, parent, null, name);
        subclass.setCasterProgression(progression);
        subclass.setSpellcastingAbility(progression == null ? null : Ability.INT);
        subclass.setSpellListClass(listClass);
        entityManager.persist(subclass);
        return subclass;
    }

    private void budget(CharacterClass cls, Subclass subclass, int level, Integer cantrips, Integer spells) {
        ClassSpellBudget row = new ClassSpellBudget(null, cls, level, cantrips, spells);
        row.setSubclass(subclass);
        entityManager.persist(row);
        entityManager.flush();
    }

    private static Class entry(CharacterClass linked, Subclass subclass, Integer level) {
        Class entry = new Class();
        entry.setLinkedClass(linked);
        entry.setLinkedSubclass(subclass);
        entry.setLevel(level);
        return entry;
    }

    private DerivedSheet sheet(Character character) {
        return sheetCalculator.derive(character);
    }

    private Spell spell(Long campaignId, String name, int level) {
        Spell spell = new Spell();
        spell.setCampaignId(campaignId);
        spell.setName(name);
        spell.setLevel(level);
        entityManager.persist(spell);
        return spell;
    }

    // --- limits ----------------------------------------------------------

    @Test
    void knownCasterReadsTheTable() {
        CharacterClass bard = global("Bard", CasterProgression.FULL, Ability.CHA);
        budget(bard, null, 2, 2, 5);
        budget(bard, null, 3, 2, 6);
        Character character = new Character();
        character.setCharisma(18);

        ClassSpellRules.Limits limits = rules.limits(sheet(character), entry(bard, null, 3));

        assertThat(limits.cantrips()).isEqualTo(2);
        assertThat(limits.spells()).isEqualTo(6);
        assertThat(limits.formula()).isFalse();
        assertThat(limits.maxSpellLevel()).isEqualTo(2);
        assertThat(limits.casts()).isTrue();
    }

    @Test
    void formulaCasterUsesTheDerivedModifier() {
        CharacterClass cleric = global("Cleric", CasterProgression.FULL, Ability.WIS);
        budget(cleric, null, 1, 3, null);
        budget(cleric, null, 3, 3, null);
        CharacterClass paladin = global("Paladin", CasterProgression.HALF, Ability.CHA);
        budget(paladin, null, 5, 0, null);
        Character character = new Character();
        character.setWisdom(16);      // +3
        character.setCharisma(14);    // +2

        ClassSpellRules.Limits clericLimits = rules.limits(sheet(character), entry(cleric, null, 3));
        ClassSpellRules.Limits paladinLimits = rules.limits(sheet(character), entry(paladin, null, 5));

        assertThat(clericLimits.cantrips()).isEqualTo(3);
        assertThat(clericLimits.spells()).isEqualTo(6);     // 3 + level 3
        assertThat(clericLimits.formula()).isTrue();
        assertThat(clericLimits.maxSpellLevel()).isEqualTo(2);
        assertThat(paladinLimits.cantrips()).isZero();
        assertThat(paladinLimits.spells()).isEqualTo(4);    // 2 + floor(5/2)
        assertThat(paladinLimits.formula()).isTrue();
        assertThat(paladinLimits.maxSpellLevel()).isEqualTo(2);
        // No cantrips, but slots: the paladin casts.
        assertThat(paladinLimits.casts()).isTrue();

        Character weak = new Character();
        weak.setWisdom(6);            // -2
        assertThat(rules.limits(sheet(weak), entry(cleric, null, 1)).spells()).isEqualTo(1);
    }

    @Test
    void subclassBudgetRowWins() {
        CharacterClass fighter = global("Fighter", CasterProgression.NONE, null);
        Subclass knight = subclass(fighter, "Eldritch Knight", CasterProgression.THIRD, null);
        // The class's own rows are never the Eldritch Knight's while the
        // subclass has a row for the level.
        budget(fighter, null, 3, 9, 9);
        budget(fighter, null, 4, 8, 8);
        budget(fighter, knight, 3, 2, 3);
        Character character = new Character();
        character.setIntelligence(16);
        Class third = entry(fighter, knight, 3);

        ClassSpellRules.Limits limits = rules.limits(sheet(character), third);

        assertThat(limits.cantrips()).isEqualTo(2);
        assertThat(limits.spells()).isEqualTo(3);
        assertThat(limits.formula()).isFalse();
        assertThat(limits.maxSpellLevel()).isEqualTo(1);
        assertThat(rules.budgetRow(third).getSubclass().getId()).isEqualTo(knight.getId());
        assertThat(rules.tableLimits(third).spells()).isEqualTo(3);

        // No subclass row for the level: the class's own row answers.
        ClassSpellBudget fallback = rules.budgetRow(entry(fighter, knight, 4));
        assertThat(fallback.getSubclass()).isNull();
        assertThat(fallback.getCantripsKnown()).isEqualTo(8);
        // Without the subclass the fighter reads its own row, and casts nothing by level.
        assertThat(rules.budgetRow(entry(fighter, null, 3)).getCantripsKnown()).isEqualTo(9);
        assertThat(rules.maxSpellLevel(entry(fighter, null, 3))).isZero();
    }

    // A row scoped to a subclass never answers for the class itself.
    @Test
    void aLevelOnlyASubclassHasARowForIsUnknownForTheClass() {
        CharacterClass fighter = global("Fighter", CasterProgression.NONE, null);
        Subclass knight = subclass(fighter, "Eldritch Knight", CasterProgression.THIRD, null);
        Subclass champion = subclass(fighter, "Champion", null, null);
        budget(fighter, knight, 7, 2, 5);

        assertThat(rules.budgetRow(entry(fighter, null, 7))).isNull();
        assertThat(rules.budgetRow(entry(fighter, champion, 7))).isNull();
        assertThat(rules.budgetRow(entry(fighter, knight, 7)).getSpellsKnown()).isEqualTo(5);
    }

    @Test
    void customClassWithoutRowsIsUnknown() {
        CharacterClass runeblade = homebrew("Runeblade", CasterProgression.HALF, Ability.CHA, null);
        Character character = new Character();
        character.setCharisma(16);
        Class fifth = entry(runeblade, null, 5);

        ClassSpellRules.Limits limits = rules.limits(sheet(character), fifth);

        assertThat(rules.budgetRow(fifth)).isNull();
        assertThat(limits.cantrips()).isNull();
        assertThat(limits.spells()).isNull();
        assertThat(limits.formula()).isFalse();
        assertThat(limits.maxSpellLevel()).isEqualTo(2);
        assertThat(limits.casts()).isTrue();
        assertThat(rules.tableLimits(fifth)).isEqualTo(limits);
    }

    @Test
    void tableLimitsLeaveAFormulaClassesSpellsNull() {
        CharacterClass cleric = global("Cleric", CasterProgression.FULL, Ability.WIS);
        budget(cleric, null, 3, 3, null);

        ClassSpellRules.Limits limits = rules.tableLimits(entry(cleric, null, 3));

        assertThat(limits.cantrips()).isEqualTo(3);
        assertThat(limits.spells()).isNull();
        assertThat(limits.formula()).isTrue();
        assertThat(limits.maxSpellLevel()).isEqualTo(2);
    }

    // "Cleric (Homebrew)" replacing the global Cleric prepares on the
    // Cleric's formula (rulesKey), with the cantrips of its OWN row.
    @Test
    void homebrewReplacingAGlobalFollowsItsRules() {
        CharacterClass cleric = global("Cleric", CasterProgression.FULL, Ability.WIS);
        budget(cleric, null, 3, 3, null);
        CharacterClass replacement = homebrew("Cleric (Homebrew)", CasterProgression.FULL, Ability.WIS, cleric);
        budget(replacement, null, 3, 4, null);
        entityManager.clear();
        Character character = new Character();
        character.setWisdom(16);      // +3
        Class third = entry(entityManager.find(CharacterClass.class, replacement.getId()), null, 3);

        ClassSpellRules.Limits limits = rules.limits(sheet(character), third);

        assertThat(limits.cantrips()).isEqualTo(4);
        assertThat(limits.spells()).isEqualTo(6);
        assertThat(limits.formula()).isTrue();
        assertThat(limits.maxSpellLevel()).isEqualTo(2);
        assertThat(rules.tableLimits(third))
                .isEqualTo(new ClassSpellRules.Limits(4, null, true, 2));
    }

    @Test
    void unlinkedEntryCastsNothing() {
        Class unlinked = entry(null, null, 5);
        unlinked.setName("Mystic");
        CharacterClass wizard = global("Wizard", CasterProgression.FULL, Ability.INT);
        budget(wizard, null, 5, 4, null);
        Class noLevel = entry(wizard, null, null);

        ClassSpellRules.Limits limits = rules.limits(sheet(new Character()), unlinked);

        assertThat(rules.budgetRow(unlinked)).isNull();
        assertThat(limits).isEqualTo(new ClassSpellRules.Limits(null, null, false, 0));
        assertThat(limits.casts()).isFalse();
        assertThat(rules.tableLimits(unlinked).casts()).isFalse();
        assertThat(rules.listSpellIds(CAMPAIGN, unlinked)).isEmpty();
        // A level the import could not read: no row, no spell level.
        assertThat(rules.budgetRow(noLevel)).isNull();
        assertThat(rules.tableLimits(noLevel).casts()).isFalse();
    }

    // --- list ------------------------------------------------------------

    // P1: the Eldritch Knight draws on the Wizard's seeded and DM lists, not
    // on the Fighter's.
    @Test
    void listSpellIdsFollowsTheSubclassListClass() {
        CharacterClass fighter = global("Fighter", CasterProgression.NONE, null);
        CharacterClass wizard = global("Wizard", CasterProgression.FULL, Ability.INT);
        Subclass knight = subclass(fighter, "Eldritch Knight", CasterProgression.THIRD, wizard);
        Subclass champion = subclass(fighter, "Champion", null, null);
        Spell fireBolt = spell(null, "Fire Bolt", 0);
        fireBolt.getCastingClasses().add(wizard);
        Spell frostLance = spell(CAMPAIGN, "Frost Lance", 2);
        Spell secondWind = spell(CAMPAIGN, "Battle Cry", 1);
        entityManager.persist(new SpellList(null, CAMPAIGN, "Wizard extras",
                new ArrayList<>(List.of(wizard)), new ArrayList<>(List.of(frostLance))));
        entityManager.persist(new SpellList(null, CAMPAIGN, "Fighter list",
                new ArrayList<>(List.of(fighter)), new ArrayList<>(List.of(secondWind))));
        entityManager.flush();

        assertThat(rules.listSpellIds(CAMPAIGN, entry(fighter, knight, 3)))
                .containsExactlyInAnyOrder(fireBolt.getId(), frostLance.getId());
        assertThat(rules.listSpellIds(CAMPAIGN, entry(fighter, champion, 3)))
                .containsExactly(secondWind.getId());
        assertThat(rules.listSpellIds(CAMPAIGN, entry(wizard, null, 3)))
                .containsExactlyInAnyOrder(fireBolt.getId(), frostLance.getId());
    }
}
