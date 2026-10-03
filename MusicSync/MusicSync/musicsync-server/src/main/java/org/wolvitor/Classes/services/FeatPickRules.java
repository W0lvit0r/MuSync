package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.services.SpellChoiceRules;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.utils.ClassNames;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.services.ClassSpellLists;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.enums.Ability;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// What a Selection allows (feats D7, D11), shared by the import (D14) and
// the D20 guards that keep an edit from stranding a pick.
@Component
@RequiredArgsConstructor
public class FeatPickRules {

    private static final Map<String, Ability> ABILITY_NAMES = Map.ofEntries(
            Map.entry("strength", Ability.STR), Map.entry("dexterity", Ability.DEX),
            Map.entry("constitution", Ability.CON), Map.entry("intelligence", Ability.INT),
            Map.entry("wisdom", Ability.WIS), Map.entry("charisma", Ability.CHA),
            Map.entry("str", Ability.STR), Map.entry("dex", Ability.DEX), Map.entry("con", Ability.CON),
            Map.entry("int", Ability.INT), Map.entry("wis", Ability.WIS), Map.entry("cha", Ability.CHA));

    private final SpellRepository spellRepository;
    private final ClassSpellLists classSpellLists;

    // D7: a spell qualifies when the campaign can see it, its level is
    // exactly `level`, and -- with a class -- it is on that class's list in
    // the campaign (seeded list plus the DM's, ClassSpellLists). The level
    // and class rule is the spell choices' own (B3a S6, SpellChoiceRules).
    public boolean spellPassesFilter(Long campaignId, Spell spell, Integer level, Long classId) {
        if (spell.getCampaignId() != null && !spell.getCampaignId().equals(campaignId)) {
            return false;
        }
        return SpellChoiceRules.fitsLevelAndClass(classSpellLists, campaignId, spell, level, classId);
    }

    // D14: the first visible spell (globals first) with this exact name that
    // passes the Selection's filter -- its ritual-only and attack-roll-only
    // restrictions included (B3a), as the editor checks them
    // (SpellChoiceRules.fits).
    public Optional<Spell> findSpell(Long campaignId, String name, Feature selection) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        Long classId = selection.getSpellClass() == null ? null : selection.getSpellClass().getId();
        return spellRepository.findVisibleByNormalizedName(campaignId, ClassNames.normalize(name)).stream()
                .filter(spell -> !selection.isRitualOnly() || spell.isRitual())
                .filter(spell -> !selection.isAttackRollOnly() || spell.isAttackRoll())
                .filter(spell -> spellPassesFilter(campaignId, spell, selection.getSpellLevel(), classId))
                .findFirst();
    }

    // D14: "Constitution" or "CON", any case.
    public static Optional<Ability> parseAbility(String text) {
        if (text == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(ABILITY_NAMES.get(text.trim().toLowerCase(Locale.ROOT)));
    }

    // D7, A12: in the allowed set; without allowRepeat never twice, with it
    // at most twice.
    public static boolean abilityAllowed(Feature selection, List<Ability> alreadyPicked, Ability ability) {
        if (!selection.getSelectionAbilities().contains(ability)) {
            return false;
        }
        long same = alreadyPicked.stream().filter(ability::equals).count();
        return selection.isAllowRepeat() ? same < 2 : same == 0;
    }
}
