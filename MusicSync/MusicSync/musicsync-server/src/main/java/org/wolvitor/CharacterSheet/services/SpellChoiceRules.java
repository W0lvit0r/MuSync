package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.Spells.services.ClassSpellLists;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

// Character creation B3a: what a spell choice (a SPELLS Selection) allows.
@Component
@RequiredArgsConstructor
public class SpellChoiceRules {

    private final SpellRepository spellRepository;
    private final ClassSpellLists classSpellLists;

    // id -> spell, only the spells the campaign can see: the global ones and
    // its own homebrew. Unknown and null ids are left out.
    public Map<Long, Spell> visibleSpells(Long campaignId, Collection<Long> ids) {
        Set<Long> wanted = ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Spell> visible = new HashMap<>();
        if (wanted.isEmpty()) {
            return visible;
        }
        for (Spell spell : spellRepository.findAllById(wanted)) {
            if (spell.getCampaignId() == null || spell.getCampaignId().equals(campaignId)) {
                visible.put(spell.getId(), spell);
            }
        }
        return visible;
    }

    // B3a S6: does this spell fit that spell choice? One rule for class,
    // subclass, species and feat choices; mirrored by the frontend (spells.ts).
    public boolean fits(Long campaignId, Feature selection, Spell spell) {
        if (selection.isRitualOnly() && !spell.isRitual()) {
            return false;
        }
        if (selection.isAttackRollOnly() && !spell.isAttackRoll()) {
            return false;
        }
        CharacterClass cls = selection.getSpellClass();
        return fitsLevelAndClass(classSpellLists, campaignId, spell, selection.getSpellLevel(),
                cls == null ? null : cls.getId());
    }

    // The level and class part of the rule, which the feat editor's guards and
    // the PDF import ask with a level and class of their own
    // (FeatPickRules.spellPassesFilter): exactly that level and, with a
    // class, on that class's list in the campaign.
    public static boolean fitsLevelAndClass(ClassSpellLists classSpellLists, Long campaignId, Spell spell,
                                            Integer level, Long classId) {
        if (level == null || spell.getLevel() != level) {
            return false;
        }
        return classId == null || classSpellLists.onClassList(campaignId, classId, spell.getId());
    }

    // The check PickRules asks, over the spells a draft names: built once per
    // validation, so the spells are loaded with one statement.
    PickRules.SpellCheck check(Long campaignId, Collection<Long> spellIds) {
        Map<Long, Spell> visible = visibleSpells(campaignId, spellIds);
        return new PickRules.SpellCheck() {
            @Override
            public boolean known(Long spellId) {
                return visible.containsKey(spellId);
            }

            @Override
            public boolean fits(Feature selection, Long spellId) {
                Spell spell = visible.get(spellId);
                return spell != null && SpellChoiceRules.this.fits(campaignId, selection, spell);
            }
        };
    }
}
