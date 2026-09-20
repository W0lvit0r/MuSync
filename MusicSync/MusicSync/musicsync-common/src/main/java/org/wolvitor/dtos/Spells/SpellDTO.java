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
import org.wolvitor.enums.SpellClassification;
import org.wolvitor.enums.SpellSchool;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SpellDTO {
    private Long id;
    private Long campaignId;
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
    // Derived server-side so the client never re-implements the rule.
    private SpellClassification classification;
    private List<SpellDamageDTO> damages = new ArrayList<>();
    private Integer targetCount;
    private List<SpellUpcastRowDTO> upcastRows = new ArrayList<>();
}
