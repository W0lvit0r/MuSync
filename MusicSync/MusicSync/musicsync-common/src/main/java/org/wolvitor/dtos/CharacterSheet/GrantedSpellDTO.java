package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SpellAccessType;

// One SpellEffect a character has through a feature or an item's passive --
// distinct from `prepared`/`available`, which are the character's OWN
// CharacterSpell rows (E2 task 4). A granted row is never added to
// `prepared`: keeping the two lists apart is what lets SpellBudgetCalculator
// keep counting only rows the player actually prepared, with zero changes
// of its own.
//
// No @AllArgsConstructor on purpose -- see SpellbookDTO.
@Getter
@Setter
@NoArgsConstructor
public class GrantedSpellDTO {

    // The SpellEffect row this entry mirrors, and the spell it grants.
    private Long spellEffectId;
    private Long spellId;
    private String spellName;
    private int spellLevel;

    private SpellAccessType accessType;

    // As stored on the SpellEffect: 1 for everything but a LIMITED pool
    // effect (Flurry-of-Blows-style, where one use costs more than 1). Final
    // review I1: a LIMITED effect spends this effect's OWN counter today --
    // it does NOT draw from the owning feature's pool. Feature-pool-fueled
    // casting (where this cost would matter) is deferred to a later epic;
    // featureId below is carried now so that epic won't need a wire change.
    private int useCost;

    // LIMITED only -- both null for PERMANENT/ALWAYS_PREPARED/EXPANDED_LIST,
    // which have no uses counter of their own (SpellEffect's own
    // enforcement: both set iff accessType == LIMITED).
    private Integer maxUses;
    private RegainAt regainAt;

    // LIMITED only. Null = never spent (no CharacterUseState row yet), same
    // "absent means zero-spent" convention CharacterActionService's
    // featureUsed uses. Left null for every non-LIMITED row -- there is
    // nothing to spend.
    private Integer used;

    // The owning feature's own name -- for an item-owned passive, the
    // passive's OWN name (the item has no feature).
    private String featureName;

    // The owning Feature's id -- null for an item-owned passive (no owning
    // Feature). Final review I1: carried now so a later feature-pool epic
    // can find the counter this effect's useCost would spend against
    // without a wire change.
    private Long featureId;

    // The owning root's display name: the class's or subclass's name, the
    // species' name, the feat's name, or the item's catalog name.
    private String sourceName;

    // Feat-owned rows only: which copy of a repeatable feat this row came
    // from, so two copies of the same feat keep separate granted rows
    // (mirrors CharacterActionDTO.characterFeatId / CharacterUseState's
    // per-copy key). Null for class/subclass/species/item rows.
    private Long characterFeatId;
}
