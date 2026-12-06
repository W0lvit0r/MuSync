package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellList;
import org.wolvitor.Spells.services.ClassSpellLists;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// B3a S6: the one fit rule of a spell choice.
@DataJpaTest
@Import({SpellChoiceRules.class, ClassSpellLists.class})
class SpellChoiceRulesTest {

    private static final long CAMPAIGN = 81L;
    private static final long OTHER_CAMPAIGN = 82L;

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private SpellChoiceRules rules;

    private Spell spell(Long campaignId, String name, int level) {
        Spell spell = new Spell();
        spell.setCampaignId(campaignId);
        spell.setName(name);
        spell.setLevel(level);
        return entityManager.persist(spell);
    }

    private CharacterClass globalClass(String name) {
        return entityManager.persist(new CharacterClass(null, null, name, new ArrayList<>()));
    }

    private static Feature spellChoice(Integer level, CharacterClass cls) {
        Feature selection = new Feature();
        selection.setKind(FeatureKind.CHOICE);
        selection.setSelectionType(SelectionType.SPELLS);
        selection.setSpellLevel(level);
        selection.setSpellClass(cls);
        return selection;
    }

    @Test
    void levelMustMatch() {
        Spell cantrip = spell(null, "Fire Bolt", 0);
        Spell first = spell(null, "Magic Missile", 1);

        assertThat(rules.fits(CAMPAIGN, spellChoice(0, null), cantrip)).isTrue();
        assertThat(rules.fits(CAMPAIGN, spellChoice(0, null), first)).isFalse();
        assertThat(rules.fits(CAMPAIGN, spellChoice(1, null), first)).isTrue();
        // A choice without a level takes nothing.
        assertThat(rules.fits(CAMPAIGN, spellChoice(null, null), cantrip)).isFalse();
    }

    @Test
    void classListIsChecked() {
        CharacterClass wizard = globalClass("Wizard");
        CharacterClass cleric = globalClass("Cleric");
        Spell fireBolt = spell(null, "Fire Bolt", 0);
        fireBolt.getCastingClasses().add(wizard);
        Spell homebrew = spell(CAMPAIGN, "Frost Bolt", 0);
        entityManager.persist(new SpellList(null, CAMPAIGN, "Cleric extras",
                new ArrayList<>(List.of(cleric)), new ArrayList<>(List.of(homebrew))));
        entityManager.flush();

        // The seeded list.
        assertThat(rules.fits(CAMPAIGN, spellChoice(0, wizard), fireBolt)).isTrue();
        assertThat(rules.fits(CAMPAIGN, spellChoice(0, cleric), fireBolt)).isFalse();
        // The campaign's DM list.
        assertThat(rules.fits(CAMPAIGN, spellChoice(0, cleric), homebrew)).isTrue();
        assertThat(rules.fits(OTHER_CAMPAIGN, spellChoice(0, cleric), homebrew)).isFalse();
        assertThat(rules.fits(CAMPAIGN, spellChoice(0, wizard), homebrew)).isFalse();
        // No class: any spell of the level.
        assertThat(rules.fits(CAMPAIGN, spellChoice(0, null), fireBolt)).isTrue();
        assertThat(rules.fits(CAMPAIGN, spellChoice(0, null), homebrew)).isTrue();
    }

    @Test
    void ritualOnly() {
        Spell ritual = spell(null, "Detect Magic", 1);
        ritual.setRitual(true);
        Spell plain = spell(null, "Magic Missile", 1);
        Feature choice = spellChoice(1, null);
        choice.setRitualOnly(true);

        assertThat(rules.fits(CAMPAIGN, choice, ritual)).isTrue();
        assertThat(rules.fits(CAMPAIGN, choice, plain)).isFalse();
    }

    @Test
    void attackRollOnly() {
        Spell attack = spell(null, "Fire Bolt", 0);
        attack.setAttackRoll(true);
        Spell plain = spell(null, "Guidance", 0);
        Feature choice = spellChoice(0, null);
        choice.setAttackRollOnly(true);

        assertThat(rules.fits(CAMPAIGN, choice, attack)).isTrue();
        assertThat(rules.fits(CAMPAIGN, choice, plain)).isFalse();
    }

    @Test
    void otherCampaignsHomebrewIsNotVisible() {
        Spell global = spell(null, "Fire Bolt", 0);
        Spell own = spell(CAMPAIGN, "Frost Bolt", 0);
        Spell foreign = spell(OTHER_CAMPAIGN, "Their Bolt", 0);
        entityManager.flush();

        assertThat(rules.visibleSpells(CAMPAIGN,
                Arrays.asList(global.getId(), own.getId(), foreign.getId(), 999_999L, null)))
                .containsOnlyKeys(global.getId(), own.getId());
        assertThat(rules.visibleSpells(CAMPAIGN, List.of())).isEmpty();
    }
}
