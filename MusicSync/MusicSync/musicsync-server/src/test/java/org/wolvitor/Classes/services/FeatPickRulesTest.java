package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellList;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// FeatPickRules: what a Selection allows (feats D7, D11, D14; A12).
@DataJpaTest
@Import({FeatPickRules.class, org.wolvitor.Spells.services.ClassSpellLists.class})
class FeatPickRulesTest {

    private static final long CAMPAIGN_ID = 51L;
    private static final long OTHER_CAMPAIGN_ID = 52L;

    @Autowired private TestEntityManager entityManager;
    @Autowired private FeatPickRules rules;

    private Spell spell(Long campaignId, String name, int level) {
        Spell spell = new Spell();
        spell.setCampaignId(campaignId);
        spell.setName(name);
        spell.setLevel(level);
        entityManager.persist(spell);
        return spell;
    }

    private CharacterClass globalClass(String name) {
        CharacterClass cls = new CharacterClass(null, null, name, new ArrayList<>());
        entityManager.persist(cls);
        return cls;
    }

    private void spellList(long campaignId, CharacterClass cls, Spell... spells) {
        entityManager.persist(new SpellList(null, campaignId, cls.getName() + " list " + campaignId,
                new ArrayList<>(List.of(cls)), new ArrayList<>(List.of(spells))));
        entityManager.flush();
    }

    private static Feature spellSelection(Integer level, CharacterClass cls) {
        Feature selection = new Feature(1L, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        selection.setKind(FeatureKind.CHOICE);
        selection.setSelectionType(SelectionType.SPELLS);
        selection.setSpellLevel(level);
        selection.setSpellClass(cls);
        return selection;
    }

    @Test
    void aSpellMustHaveTheExactLevelAndBeVisible() { // D7 [mutate]
        Spell cantrip = spell(null, "Fire Bolt", 0);
        Spell homebrew = spell(OTHER_CAMPAIGN_ID, "Frost Bolt", 0);

        assertThat(rules.spellPassesFilter(CAMPAIGN_ID, cantrip, 0, null)).isTrue();
        assertThat(rules.spellPassesFilter(CAMPAIGN_ID, cantrip, 1, null)).isFalse();
        assertThat(rules.spellPassesFilter(CAMPAIGN_ID, homebrew, 0, null)).isFalse();
        assertThat(rules.spellPassesFilter(OTHER_CAMPAIGN_ID, homebrew, 0, null)).isTrue();
    }

    @Test
    void aClassFilterNeedsASpellListOfThatClassInTheCampaign() { // D7 [mutate]
        CharacterClass wizard = globalClass("Wizard");
        CharacterClass cleric = globalClass("Cleric");
        Spell fireBolt = spell(null, "Fire Bolt", 0);
        Spell light = spell(null, "Light", 0);
        spellList(CAMPAIGN_ID, wizard, fireBolt);
        spellList(OTHER_CAMPAIGN_ID, wizard, light);
        spellList(CAMPAIGN_ID, cleric, light);

        assertThat(rules.spellPassesFilter(CAMPAIGN_ID, fireBolt, 0, wizard.getId())).isTrue();
        // Light is on a Wizard list, but in another campaign, and on a Cleric list here.
        assertThat(rules.spellPassesFilter(CAMPAIGN_ID, light, 0, wizard.getId())).isFalse();
        assertThat(rules.spellPassesFilter(CAMPAIGN_ID, light, 0, cleric.getId())).isTrue();
    }

    @Test
    void findSpellMatchesTheTrimmedNameAndTheFilter() { // D14
        CharacterClass wizard = globalClass("Wizard");
        Spell fireBolt = spell(null, "Fire Bolt", 0);
        spell(null, "Magic Missile", 1);
        spellList(CAMPAIGN_ID, wizard, fireBolt);

        assertThat(rules.findSpell(CAMPAIGN_ID, "  fire bolt ", spellSelection(0, wizard))).contains(fireBolt);
        assertThat(rules.findSpell(CAMPAIGN_ID, "Magic Missile", spellSelection(0, wizard))).isEmpty();
        assertThat(rules.findSpell(CAMPAIGN_ID, "Magic Missile", spellSelection(1, null))).isPresent();
        assertThat(rules.findSpell(CAMPAIGN_ID, "Unknown", spellSelection(0, null))).isEmpty();
    }

    // B3a: the import stores no pick the editor would reject.
    @Test
    void findSpellHonoursRitualOnlyAndAttackRollOnly() {
        Spell alarm = spell(null, "Alarm", 1);
        alarm.setRitual(true);
        spell(null, "Shield", 1);
        Spell fireBolt = spell(null, "Fire Bolt", 0);
        fireBolt.setAttackRoll(true);
        spell(null, "Light", 0);
        entityManager.flush();
        Feature rituals = spellSelection(1, null);
        rituals.setRitualOnly(true);
        Feature attacks = spellSelection(0, null);
        attacks.setAttackRollOnly(true);

        assertThat(rules.findSpell(CAMPAIGN_ID, "Alarm", rituals)).contains(alarm);
        assertThat(rules.findSpell(CAMPAIGN_ID, "Shield", rituals)).isEmpty();
        assertThat(rules.findSpell(CAMPAIGN_ID, "Fire Bolt", attacks)).contains(fireBolt);
        assertThat(rules.findSpell(CAMPAIGN_ID, "Light", attacks)).isEmpty();
    }

    @Test
    void parseAbilityReadsFullNamesAndAbbreviations() { // D14
        assertThat(FeatPickRules.parseAbility("Constitution")).contains(Ability.CON);
        assertThat(FeatPickRules.parseAbility(" cha ")).contains(Ability.CHA);
        assertThat(FeatPickRules.parseAbility("Luck")).isEmpty();
    }

    @Test
    void anAbilityMustBeAllowedAndMayRepeatOnlyOnceWithAllowRepeat() { // D7, A12 [mutate]
        Feature selection = new Feature(2L, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        selection.setKind(FeatureKind.CHOICE);
        selection.setSelectionType(SelectionType.ABILITY);
        selection.getSelectionAbilities().addAll(List.of(Ability.STR, Ability.DEX));

        assertThat(FeatPickRules.abilityAllowed(selection, List.of(), Ability.STR)).isTrue();
        assertThat(FeatPickRules.abilityAllowed(selection, List.of(), Ability.CON)).isFalse();
        assertThat(FeatPickRules.abilityAllowed(selection, List.of(Ability.STR), Ability.STR)).isFalse();
        selection.setAllowRepeat(true);
        assertThat(FeatPickRules.abilityAllowed(selection, List.of(Ability.STR), Ability.STR)).isTrue();
        assertThat(FeatPickRules.abilityAllowed(selection, List.of(Ability.STR, Ability.STR), Ability.STR)).isFalse();
    }
}
