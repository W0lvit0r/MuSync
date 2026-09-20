package org.wolvitor.dtos.Spells;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

import java.util.List;
import java.util.Optional;

// NON_NULL keeps the absent/null distinction on the way out too (tests,
// clients), same as CatalogItemRequestDTO/ArmorStatsRequestDTO.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SpellRequestDTO {
    private String name;
    private int level;
    private SpellSchool school;
    private CastingTime castingTime;
    private int castingTimeAmount;
    private RangeType rangeType;
    private Integer rangeFeet;
    private AreaOfEffectShape areaOfEffectShape;
    private Integer areaOfEffectSize;
    private Integer areaOfEffectSize2;
    private boolean verbalComponent;
    private boolean somaticComponent;
    private boolean materialComponent;
    private String materialDescription;
    private boolean concentration;
    private boolean ritual;
    private int duration;
    private DurationUnit durationUnit;
    private String description;
    private String higherLevelDescription;
    // Boolean (boxed), not boolean: buildSpellRequest
    // (src/pages/DmSpace/Spells/spellForm.ts) doesn't send this field at
    // all yet, and a plain primitive can't tell "absent" apart from
    // "explicitly false" -- both would deserialize to false, and that false
    // would silently overwrite a true stored on the spell on every edit
    // through that caller. Boxed and uninitialized, an absent key
    // deserializes to null ("leave unchanged"); an explicit true or false
    // still sets it. There's no meaningful "clear" state for a boolean flag
    // distinct from "set it to false", so no Optional<Boolean> wrapper is
    // needed here -- same shape as CatalogItemRequestDTO.attunable and
    // ArmorStatsRequestDTO.stealthDisadvantage. See
    // SpellManagementService.applyRequest.
    private Boolean attackRoll;
    // Optional<Ability>, not Ability: unlike attackRoll, null IS a
    // meaningful, distinct target state here -- "this spell requires no
    // saving throw" -- not just "unset". buildSpellRequest doesn't send
    // this field either, so the same absent-vs-explicit-null distinction
    // damages and attackRoll need applies here too: an absent key must
    // leave the spell's saveAbility untouched, while an explicit
    // "saveAbility": null must clear it. Same shape as
    // ArmorStatsRequestDTO.ability ("ability null = NONE"). See
    // SpellManagementService.applyRequest.
    private Optional<Ability> saveAbility;
    // No field initializer, deliberately: buildSpellRequest
    // (src/pages/DmSpace/Spells/spellForm.ts) predates this field and never
    // sends a "damages" key. With an initializer, Jackson leaves that
    // default in place on an absent key -- indistinguishable from an
    // explicit "damages": [] -- and every edit through that caller wiped a
    // spell's damage rows. Without one, an absent key deserializes to null
    // ("leave unchanged") while an explicit [] deserializes to a non-null
    // empty list ("clear all"). See SpellManagementService.applyDamages,
    // which relies on exactly this distinction, and
    // ClassManagementService.updateClass for the same reasoning applied to
    // casterProgression.
    private List<SpellDamageDTO> damages;
    // Boxed, no initializer: buildSpellRequest doesn't send "targetCount"
    // either, so the same absent-vs-explicit distinction damages needs
    // applies here -- an absent key must leave the spell's targetCount
    // untouched. Unlike damages/upcastRows there's no meaningful "clear"
    // state distinct from "set it back to the default", so this follows
    // attackRoll's shape (sentOr, not sentOrCleared) rather than damages'.
    // See SpellManagementService.applyRequest.
    private Integer targetCount;
    // No field initializer, deliberately -- see the identical comment on
    // `damages` in this class. buildSpellRequest
    // (src/pages/DmSpace/Spells/spellForm.ts) sends exactly 20 keys and
    // "upcastRows" is not among them. With an initializer, Jackson leaves
    // the empty list in place on an absent key, indistinguishable from an
    // explicit "upcastRows": [], and applyUpcastRows would wipe every
    // stored row on every edit through that caller.
    private List<SpellUpcastRowDTO> upcastRows;
}
