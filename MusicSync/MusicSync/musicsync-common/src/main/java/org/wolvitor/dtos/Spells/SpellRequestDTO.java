package org.wolvitor.dtos.Spells;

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

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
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
    private boolean attackRoll;
    private Ability saveAbility;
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
}
