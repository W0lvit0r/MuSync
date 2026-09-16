package org.wolvitor.Spells.importer;

import org.junit.jupiter.api.Test;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;

import static org.assertj.core.api.Assertions.assertThat;

class Open5eSpellRangeDurationParserTest {

    // -- range type: verified against Acid Arrow ("90 feet"), Alter Self
    // ("Self"), Arcane Lock ("Touch"), Sending ("Unlimited") --

    @Test
    void parsesKnownRangeTextKeywords() {
        assertThat(Open5eSpellRangeDurationParser.parseRangeType("Self")).isEqualTo(RangeType.SELF);
        assertThat(Open5eSpellRangeDurationParser.parseRangeType("Touch")).isEqualTo(RangeType.TOUCH);
        assertThat(Open5eSpellRangeDurationParser.parseRangeType("Unlimited")).isEqualTo(RangeType.UNLIMITED);
        assertThat(Open5eSpellRangeDurationParser.parseRangeType("Sight")).isEqualTo(RangeType.SIGHT);
    }

    @Test
    void parsesNumericRangeTextAsRanged() {
        assertThat(Open5eSpellRangeDurationParser.parseRangeType("90 feet")).isEqualTo(RangeType.RANGED);
        assertThat(Open5eSpellRangeDurationParser.parseRangeType(null)).isEqualTo(RangeType.RANGED);
    }

    // -- shape: verified against Alarm ("cube"/20), Fireball ("sphere"/20),
    // Lightning Bolt (null/null -- a known AoE spell Open5e doesn't expose
    // structurally, exactly the epic's manual-review case) --

    @Test
    void mapsShapeTypesDirectly() {
        assertThat(Open5eSpellRangeDurationParser.parseShape("cone")).isEqualTo(AreaOfEffectShape.CONE);
        assertThat(Open5eSpellRangeDurationParser.parseShape("cube")).isEqualTo(AreaOfEffectShape.CUBE);
        assertThat(Open5eSpellRangeDurationParser.parseShape("cylinder")).isEqualTo(AreaOfEffectShape.CYLINDER);
        assertThat(Open5eSpellRangeDurationParser.parseShape("line")).isEqualTo(AreaOfEffectShape.LINE);
        assertThat(Open5eSpellRangeDurationParser.parseShape("sphere")).isEqualTo(AreaOfEffectShape.SPHERE);
    }

    @Test
    void nullShapeTypeMeansNoAreaOfEffect() {
        assertThat(Open5eSpellRangeDurationParser.parseShape(null)).isEqualTo(AreaOfEffectShape.NONE);
    }

    // -- duration: verified against Acid Arrow ("instantaneous"), Arcane
    // Lock ("until dispelled"), Alarm ("8 hours"), a homebrew-style
    // capitalization variant, and Astral Projection ("special") --

    @Test
    void parsesInstantaneousAndUntilDispelled() {
        assertThat(Open5eSpellRangeDurationParser.parseDuration("instantaneous"))
                .isEqualTo(new Open5eSpellRangeDurationParser.ParsedDuration(0, DurationUnit.INSTANTANEOUS));
        assertThat(Open5eSpellRangeDurationParser.parseDuration("until dispelled"))
                .isEqualTo(new Open5eSpellRangeDurationParser.ParsedDuration(0, DurationUnit.UNTIL_DISPELLED));
        assertThat(Open5eSpellRangeDurationParser.parseDuration("Until dispelled"))
                .isEqualTo(new Open5eSpellRangeDurationParser.ParsedDuration(0, DurationUnit.UNTIL_DISPELLED));
    }

    @Test
    void parsesAmountAndUnitDurations() {
        assertThat(Open5eSpellRangeDurationParser.parseDuration("1 round"))
                .isEqualTo(new Open5eSpellRangeDurationParser.ParsedDuration(1, DurationUnit.ROUND));
        assertThat(Open5eSpellRangeDurationParser.parseDuration("1 minute"))
                .isEqualTo(new Open5eSpellRangeDurationParser.ParsedDuration(1, DurationUnit.MINUTE));
        assertThat(Open5eSpellRangeDurationParser.parseDuration("8 hours"))
                .isEqualTo(new Open5eSpellRangeDurationParser.ParsedDuration(8, DurationUnit.HOUR));
        assertThat(Open5eSpellRangeDurationParser.parseDuration("10 days"))
                .isEqualTo(new Open5eSpellRangeDurationParser.ParsedDuration(10, DurationUnit.DAY));
    }

    @Test
    void fallsBackToInstantaneousForUnrecognizedDuration() {
        assertThat(Open5eSpellRangeDurationParser.parseDuration("special"))
                .isEqualTo(new Open5eSpellRangeDurationParser.ParsedDuration(0, DurationUnit.INSTANTANEOUS));
        assertThat(Open5eSpellRangeDurationParser.parseDuration(null))
                .isEqualTo(new Open5eSpellRangeDurationParser.ParsedDuration(0, DurationUnit.INSTANTANEOUS));
    }

    // -- casting time: verified against Acid Arrow ("action"), Shield
    // ("reaction"), Healing Word ("bonus-action"), Alarm ("1minute"),
    // Antipathy/Sympathy ("1hour"), Animal Messenger's ritual variant
    // ("10minutes") --

    @Test
    void parsesFixedCastingTimeWords() {
        assertThat(Open5eSpellRangeDurationParser.parseCastingTime("action"))
                .isEqualTo(new Open5eSpellRangeDurationParser.ParsedCastingTime(1, CastingTime.ACTION));
        assertThat(Open5eSpellRangeDurationParser.parseCastingTime("bonus-action"))
                .isEqualTo(new Open5eSpellRangeDurationParser.ParsedCastingTime(1, CastingTime.BONUS_ACTION));
        assertThat(Open5eSpellRangeDurationParser.parseCastingTime("reaction"))
                .isEqualTo(new Open5eSpellRangeDurationParser.ParsedCastingTime(1, CastingTime.REACTION));
    }

    @Test
    void parsesAmountAndUnitCastingTimes() {
        assertThat(Open5eSpellRangeDurationParser.parseCastingTime("1minute"))
                .isEqualTo(new Open5eSpellRangeDurationParser.ParsedCastingTime(1, CastingTime.MINUTE));
        assertThat(Open5eSpellRangeDurationParser.parseCastingTime("10minutes"))
                .isEqualTo(new Open5eSpellRangeDurationParser.ParsedCastingTime(10, CastingTime.MINUTE));
        assertThat(Open5eSpellRangeDurationParser.parseCastingTime("1hour"))
                .isEqualTo(new Open5eSpellRangeDurationParser.ParsedCastingTime(1, CastingTime.HOUR));
    }

    @Test
    void fallsBackToOneActionForUnrecognizedCastingTime() {
        assertThat(Open5eSpellRangeDurationParser.parseCastingTime(null))
                .isEqualTo(new Open5eSpellRangeDurationParser.ParsedCastingTime(1, CastingTime.ACTION));
    }
}
