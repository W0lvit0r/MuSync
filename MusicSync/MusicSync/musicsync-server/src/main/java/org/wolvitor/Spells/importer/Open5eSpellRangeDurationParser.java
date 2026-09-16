package org.wolvitor.Spells.importer;

import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Open5eSpellRangeDurationParser {

    private static final Pattern DURATION_PATTERN =
            Pattern.compile("^(\\d+)\\s+(round|minute|hour|day)s?$", Pattern.CASE_INSENSITIVE);

    private static final Pattern CASTING_TIME_PATTERN =
            Pattern.compile("^(\\d+)(minute|hour)s?$", Pattern.CASE_INSENSITIVE);

    private Open5eSpellRangeDurationParser() {
    }

    public record ParsedDuration(int amount, DurationUnit unit) {
    }

    public record ParsedCastingTime(int amount, CastingTime unit) {
    }

    public static RangeType parseRangeType(String rangeText) {
        if (rangeText == null) {
            return RangeType.RANGED;
        }
        String value = rangeText.trim();
        if (value.equalsIgnoreCase("self")) {
            return RangeType.SELF;
        }
        if (value.equalsIgnoreCase("touch")) {
            return RangeType.TOUCH;
        }
        if (value.equalsIgnoreCase("sight")) {
            return RangeType.SIGHT;
        }
        if (value.equalsIgnoreCase("unlimited")) {
            return RangeType.UNLIMITED;
        }
        return RangeType.RANGED;
    }

    public static AreaOfEffectShape parseShape(String shapeType) {
        if (shapeType == null) {
            return AreaOfEffectShape.NONE;
        }
        return switch (shapeType.toLowerCase(Locale.ROOT)) {
            case "cone" -> AreaOfEffectShape.CONE;
            case "cube" -> AreaOfEffectShape.CUBE;
            case "cylinder" -> AreaOfEffectShape.CYLINDER;
            case "line" -> AreaOfEffectShape.LINE;
            case "sphere" -> AreaOfEffectShape.SPHERE;
            default -> AreaOfEffectShape.NONE;
        };
    }

    public static ParsedDuration parseDuration(String raw) {
        if (raw == null) {
            return new ParsedDuration(0, DurationUnit.INSTANTANEOUS);
        }
        String value = raw.trim();
        if (value.equalsIgnoreCase("instantaneous")) {
            return new ParsedDuration(0, DurationUnit.INSTANTANEOUS);
        }
        if (value.equalsIgnoreCase("until dispelled")) {
            return new ParsedDuration(0, DurationUnit.UNTIL_DISPELLED);
        }
        Matcher matcher = DURATION_PATTERN.matcher(value);
        if (matcher.matches()) {
            int amount = Integer.parseInt(matcher.group(1));
            DurationUnit unit = switch (matcher.group(2).toLowerCase(Locale.ROOT)) {
                case "round" -> DurationUnit.ROUND;
                case "minute" -> DurationUnit.MINUTE;
                case "hour" -> DurationUnit.HOUR;
                case "day" -> DurationUnit.DAY;
                default -> DurationUnit.INSTANTANEOUS;
            };
            return new ParsedDuration(amount, unit);
        }
        // "special" and any other unrecognized value (rare -- e.g. Astral
        // Projection) needs the same manual-review pass as AoE gaps.
        return new ParsedDuration(0, DurationUnit.INSTANTANEOUS);
    }

    public static ParsedCastingTime parseCastingTime(String raw) {
        if (raw == null) {
            return new ParsedCastingTime(1, CastingTime.ACTION);
        }
        String value = raw.trim();
        if (value.equalsIgnoreCase("action")) {
            return new ParsedCastingTime(1, CastingTime.ACTION);
        }
        if (value.equalsIgnoreCase("bonus-action")) {
            return new ParsedCastingTime(1, CastingTime.BONUS_ACTION);
        }
        if (value.equalsIgnoreCase("reaction")) {
            return new ParsedCastingTime(1, CastingTime.REACTION);
        }
        Matcher matcher = CASTING_TIME_PATTERN.matcher(value);
        if (matcher.matches()) {
            int amount = Integer.parseInt(matcher.group(1));
            CastingTime unit = matcher.group(2).equalsIgnoreCase("hour") ? CastingTime.HOUR : CastingTime.MINUTE;
            return new ParsedCastingTime(amount, unit);
        }
        return new ParsedCastingTime(1, CastingTime.ACTION);
    }
}
