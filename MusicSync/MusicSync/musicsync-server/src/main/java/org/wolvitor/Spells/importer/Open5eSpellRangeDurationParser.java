package org.wolvitor.Spells.importer;

import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;

import java.util.Locale;
import java.util.Optional;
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

    // The base spell's own `duration` is a primitive int -- every spell
    // must end up with SOME value, so an unrecognized string falling back
    // to "0 instantaneous" is the correct, deliberate behaviour here. Kept
    // as the permissive wrapper around tryParseDuration below rather than
    // changed, so this fallback stays exactly as every existing caller and
    // test expects.
    public static ParsedDuration parseDuration(String raw) {
        return tryParseDuration(raw).orElse(new ParsedDuration(0, DurationUnit.INSTANTANEOUS));
    }

    // A caller whose target column means "unchanged" when absent (an
    // upcast row's `duration`/`durationUnit`, both boxed for exactly this
    // reason) cannot use parseDuration's fallback -- "0 instantaneous" is a
    // real, concrete value, not "unparsed". This is the same distinction
    // that already exists between the base spell's damage_roll handling and
    // an upcast row's: one primitive field must always have a value, the
    // other must be able to say "no change".
    public static Optional<ParsedDuration> tryParseDuration(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String value = raw.trim();
        if (value.equalsIgnoreCase("instantaneous")) {
            return Optional.of(new ParsedDuration(0, DurationUnit.INSTANTANEOUS));
        }
        if (value.equalsIgnoreCase("until dispelled")) {
            return Optional.of(new ParsedDuration(0, DurationUnit.UNTIL_DISPELLED));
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
            return Optional.of(new ParsedDuration(amount, unit));
        }
        // "special" and any other unrecognized value (rare -- e.g. Astral
        // Projection) needs the same manual-review pass as AoE gaps --
        // reported as "not parsed", not guessed at.
        return Optional.empty();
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
