package org.wolvitor.Spells.services;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellList;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

// B3a S2/P2: the single rule for "a class's spells in a campaign".
@DataJpaTest
@Import(ClassSpellLists.class)
class ClassSpellListsTest {

    private static final long CAMPAIGN = 71L;
    private static final long OTHER_CAMPAIGN = 72L;

    @Autowired private TestEntityManager entityManager;
    @Autowired private ClassSpellLists lists;

    private Spell spell(Long campaignId, String name, int level) {
        Spell spell = new Spell();
        spell.setCampaignId(campaignId);
        spell.setName(name);
        spell.setLevel(level);
        entityManager.persist(spell);
        return spell;
    }

    private CharacterClass cls(Long campaignId, String name, CharacterClass replaces) {
        CharacterClass cls = new CharacterClass(null, campaignId, name, new ArrayList<>());
        cls.setReplacesClass(replaces);
        entityManager.persist(cls);
        return cls;
    }

    private void seed(Spell spell, CharacterClass... classes) {
        spell.getCastingClasses().addAll(List.of(classes));
        entityManager.flush();
    }

    private void dmList(long campaignId, CharacterClass cls, Spell... spells) {
        entityManager.persist(new SpellList(null, campaignId, cls.getName() + " list " + campaignId,
                new ArrayList<>(List.of(cls)), new ArrayList<>(List.of(spells))));
        entityManager.flush();
    }

    @Test
    void seededSpellIsOnItsClass() {
        CharacterClass wizard = cls(null, "Wizard", null);
        CharacterClass cleric = cls(null, "Cleric", null);
        Spell fireBolt = spell(null, "Fire Bolt", 0);
        seed(fireBolt, wizard);

        assertThat(lists.onClassList(CAMPAIGN, wizard.getId(), fireBolt.getId())).isTrue();
        assertThat(lists.onClassList(CAMPAIGN, cleric.getId(), fireBolt.getId())).isFalse();
    }

    @Test
    void dmListAddsASpell() {
        CharacterClass wizard = cls(null, "Wizard", null);
        Spell homebrew = spell(CAMPAIGN, "Frost Lance", 2);
        dmList(CAMPAIGN, wizard, homebrew);

        assertThat(lists.onClassList(CAMPAIGN, wizard.getId(), homebrew.getId())).isTrue();
    }

    @Test
    void dmListOfAnotherCampaignDoesNotCount() {
        CharacterClass wizard = cls(null, "Wizard", null);
        Spell theirs = spell(OTHER_CAMPAIGN, "Their Spell", 2);
        dmList(OTHER_CAMPAIGN, wizard, theirs);

        assertThat(lists.onClassList(CAMPAIGN, wizard.getId(), theirs.getId())).isFalse();
        assertThat(lists.spellIdsOf(CAMPAIGN, List.of(wizard.getId()))).doesNotContain(theirs.getId());
    }

    @Test
    void replacingClassInheritsTheSeededList() {
        CharacterClass wizard = cls(null, "Wizard", null);
        CharacterClass arcanist = cls(CAMPAIGN, "Arcanist", wizard);
        Spell fireBolt = spell(null, "Fire Bolt", 0);
        seed(fireBolt, wizard);
        entityManager.clear();

        assertThat(lists.onClassList(CAMPAIGN, arcanist.getId(), fireBolt.getId())).isTrue();
        CharacterClass reloaded = entityManager.find(CharacterClass.class, arcanist.getId());
        assertThat(lists.listClassIds(reloaded)).containsExactlyInAnyOrder(arcanist.getId(), wizard.getId());
    }

    @Test
    void replacingClassAlsoGetsItsOwnDmList() {
        CharacterClass wizard = cls(null, "Wizard", null);
        CharacterClass arcanist = cls(CAMPAIGN, "Arcanist", wizard);
        Spell ownSpell = spell(CAMPAIGN, "Rune Bolt", 1);
        dmList(CAMPAIGN, arcanist, ownSpell);
        entityManager.clear();

        assertThat(lists.onClassList(CAMPAIGN, arcanist.getId(), ownSpell.getId())).isTrue();
    }

    @Test
    void classIdsBySpellIncludesReplacingHomebrewClasses() {
        CharacterClass wizard = cls(null, "Wizard", null);
        CharacterClass cleric = cls(null, "Cleric", null);
        CharacterClass arcanist = cls(CAMPAIGN, "Arcanist", wizard);
        CharacterClass otherArcanist = cls(OTHER_CAMPAIGN, "Other Arcanist", wizard);
        Spell fireBolt = spell(null, "Fire Bolt", 0);
        Spell bless = spell(null, "Bless", 1);
        Spell frostLance = spell(CAMPAIGN, "Frost Lance", 2);
        seed(fireBolt, wizard);
        seed(bless, cleric);
        dmList(CAMPAIGN, cleric, frostLance);
        entityManager.clear();

        Map<Long, Set<Long>> bySpell = lists.classIdsBySpell(CAMPAIGN);

        assertThat(bySpell.get(fireBolt.getId())).containsExactlyInAnyOrder(wizard.getId(), arcanist.getId());
        assertThat(bySpell.get(bless.getId())).containsExactly(cleric.getId());
        assertThat(bySpell.get(frostLance.getId())).containsExactly(cleric.getId());
        assertThat(bySpell.get(fireBolt.getId())).doesNotContain(otherArcanist.getId());
    }

    @Test
    void spellIdsOfUnionsSeededAndDmLists() {
        CharacterClass wizard = cls(null, "Wizard", null);
        Spell fireBolt = spell(null, "Fire Bolt", 0);
        Spell frostLance = spell(CAMPAIGN, "Frost Lance", 2);
        seed(fireBolt, wizard);
        dmList(CAMPAIGN, wizard, frostLance);

        assertThat(lists.spellIdsOf(CAMPAIGN, List.of(wizard.getId())))
                .containsExactlyInAnyOrder(fireBolt.getId(), frostLance.getId());
        assertThat(lists.spellIdsOf(CAMPAIGN, List.of())).isEmpty();
    }

    // P1: a casting subclass names the class whose list it uses.
    private Class entry(CharacterClass linked, Subclass subclass) {
        Class entry = new Class();
        entry.setLinkedClass(linked);
        entry.setLinkedSubclass(subclass);
        return entry;
    }

    private Subclass subclass(CharacterClass parent, CasterProgression progression, CharacterClass listClass) {
        Subclass subclass = new Subclass(null, parent, null, "Eldritch Knight");
        subclass.setCasterProgression(progression);
        subclass.setSpellListClass(listClass);
        entityManager.persist(subclass);
        return subclass;
    }

    @Test
    void subclassCasterUsesItsSpellListClass() {
        CharacterClass fighter = cls(null, "Fighter", null);
        CharacterClass wizard = cls(null, "Wizard", null);
        CharacterClass arcanist = cls(CAMPAIGN, "Arcanist", wizard);
        Subclass knight = subclass(fighter, CasterProgression.THIRD, arcanist);
        entityManager.clear();

        Class reloaded = entry(entityManager.find(CharacterClass.class, fighter.getId()),
                entityManager.find(Subclass.class, knight.getId()));

        assertThat(lists.listClassIds(reloaded)).containsExactlyInAnyOrder(arcanist.getId(), wizard.getId());
    }

    @Test
    void subclassWithoutListClassUsesTheClass() {
        CharacterClass fighter = cls(null, "Fighter", null);
        Subclass knight = subclass(fighter, CasterProgression.THIRD, null);

        assertThat(lists.listClassIds(entry(fighter, knight))).containsExactly(fighter.getId());
    }

    @Test
    void nonCastingSubclassIgnoresItsListClass() {
        CharacterClass fighter = cls(null, "Fighter", null);
        CharacterClass wizard = cls(null, "Wizard", null);

        assertThat(lists.listClassIds(entry(fighter, subclass(fighter, CasterProgression.NONE, wizard))))
                .containsExactly(fighter.getId());
        assertThat(lists.listClassIds(entry(fighter, subclass(fighter, null, wizard))))
                .containsExactly(fighter.getId());
    }

    @Test
    void unlinkedEntryHasNoListClasses() {
        assertThat(lists.listClassIds(entry(null, null))).isEmpty();
    }
}
