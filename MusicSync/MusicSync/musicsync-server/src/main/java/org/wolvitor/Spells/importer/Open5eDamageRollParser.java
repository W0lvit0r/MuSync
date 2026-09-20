package org.wolvitor.Spells.importer;

import org.wolvitor.enums.DamageDie;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Open5e's v2 `damage_roll` is a free-text dice expression. Observed
// shapes in the SRD set: "4d4", "10d6+40", and a bare "20" for flat-only
// damage. Anything else is left unparsed rather than guessed at -- the
// verification pass flags those spells for hand-curation.
public final class Open5eDamageRollParser {

    private static final Pattern DICE = Pattern.compile("^(?:(\\d+)d(\\d+))?(?:\\+(\\d+))?$");

    private Open5eDamageRollParser() {
    }

    public record ParsedDamageRoll(int amount, DamageDie die, Integer flatDamage) {
    }

    public static Optional<ParsedDamageRoll> parse(String damageRoll) {
        if (damageRoll == null || damageRoll.isBlank()) {
            return Optional.empty();
        }
        String trimmed = damageRoll.trim();

        // A bare number is flat-only damage, which the regex below would
        // otherwise reject (its flat group requires a leading '+').
        if (trimmed.matches("\\d+")) {
            return Optional.of(new ParsedDamageRoll(0, DamageDie.NONE, Integer.valueOf(trimmed)));
        }

        Matcher matcher = DICE.matcher(trimmed);
        if (!matcher.matches() || matcher.group(1) == null) {
            return Optional.empty();
        }

        DamageDie die = toDie(Integer.parseInt(matcher.group(2)));
        if (die == null) {
            return Optional.empty();
        }
        Integer flat = matcher.group(3) == null ? null : Integer.valueOf(matcher.group(3));
        return Optional.of(new ParsedDamageRoll(Integer.parseInt(matcher.group(1)), die, flat));
    }

    private static DamageDie toDie(int sides) {
        return switch (sides) {
            case 4 -> DamageDie.D4;
            case 6 -> DamageDie.D6;
            case 8 -> DamageDie.D8;
            case 10 -> DamageDie.D10;
            case 12 -> DamageDie.D12;
            case 20 -> DamageDie.D20;
            default -> null;
        };
    }
}
