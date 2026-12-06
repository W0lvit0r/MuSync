package org.wolvitor.CharacterSheet.pdfimport;

import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.DefenseEntry;
import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.enums.DefenseTypes;
import org.wolvitor.enums.Defendables;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SpeedType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class BattleDefensesImporter {

    private static final Pattern SPEED_ENTRY = Pattern.compile("(\\d+)\\s*ft\\.?\\s*\\(([A-Za-z]+)\\)");
    private static final Pattern SENSE_AMOUNT = Pattern.compile("(\\d+)");

    public void apply(Map<String, String> fields, Character character) {
        Integer maxHp = PdfValueParsing.parseSignedInt(fields.getOrDefault("MaxHP", ""));
        character.setMaxHp(maxHp);

        Integer currentHp = PdfValueParsing.parseSignedInt(fields.getOrDefault("CurrentHP", ""));
        character.setCurrentHp(currentHp != null ? currentHp : maxHp);

        character.setTempHp(PdfValueParsing.parseWeightOrZero(fields.getOrDefault("TempHP", "")));
        character.setInitiative(PdfValueParsing.parseSignedInt(fields.getOrDefault("Init", "")));
        character.setArmorClass(PdfValueParsing.parseSignedInt(fields.getOrDefault("AC", "")));

        character.setDefenses(parseDefenses(fields.getOrDefault("Defenses", "")));

        applySpeeds(fields.getOrDefault("Speed", ""), character);
        applySenses(fields.getOrDefault("AdditionalSenses", ""), character);

        character.setPassivePerception(PdfValueParsing.parseSignedInt(fields.getOrDefault("Passive1", "")));
        character.setPassiveInsight(PdfValueParsing.parseSignedInt(fields.getOrDefault("Passive2", "")));
        character.setPassiveInvestigation(PdfValueParsing.parseSignedInt(fields.getOrDefault("Passive3", "")));

        character.setHeroicInspiration(!fields.getOrDefault("Inspiration", "").isBlank());
    }

    private List<DefenseEntry> parseDefenses(String raw) {
        List<DefenseEntry> entries = new ArrayList<>();
        if (raw.isBlank()) {
            return entries;
        }
        for (String line : raw.split("\\R")) {
            String trimmedLine = line.trim();
            if (trimmedLine.isEmpty()) {
                continue;
            }
            int separatorIndex = trimmedLine.indexOf(" - ");
            if (separatorIndex < 0) {
                continue;
            }
            DefenseTypes defenseType = parseDefenseType(trimmedLine.substring(0, separatorIndex).trim());
            if (defenseType == null) {
                continue;
            }
            String itemsPart = trimmedLine.substring(separatorIndex + 3);
            for (String item : itemsPart.split(",")) {
                String cleaned = item.trim();
                while (cleaned.endsWith("*")) {
                    cleaned = cleaned.substring(0, cleaned.length() - 1).trim();
                }
                if (cleaned.isEmpty()) {
                    continue;
                }
                Defendables defendable = parseDefendable(cleaned);
                if (defendable == null) {
                    // Unmatched Defendable token (e.g. homebrew text like
                    // "Magical Sleep") -- skipped silently, the same rule
                    // used for an unmatched AdditionalSenses token below.
                    continue;
                }
                entries.add(new DefenseEntry(defenseType, defendable));
            }
        }
        return entries;
    }

    private DefenseTypes parseDefenseType(String category) {
        String normalized = category.toUpperCase();
        if (normalized.startsWith("RESISTANCE")) {
            return DefenseTypes.RESISTANCE;
        }
        if (normalized.startsWith("IMMUNIT")) {
            return DefenseTypes.IMMUNITY;
        }
        if (normalized.startsWith("VULNERABILIT")) {
            return DefenseTypes.VULNERABILITY;
        }
        return null;
    }

    private Defendables parseDefendable(String item) {
        String normalized = item.trim().toUpperCase().replace(' ', '_');
        try {
            return Defendables.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void applySpeeds(String raw, Character character) {
        if (raw.isBlank()) {
            return;
        }
        Matcher matcher = SPEED_ENTRY.matcher(raw);
        while (matcher.find()) {
            Integer amount = PdfValueParsing.parseSignedInt(matcher.group(1));
            if (amount == null) {
                // Regex-guarded to digits-only, but an absurdly long
                // digit string can still overflow int -- skip rather than
                // create an entry with a null base value.
                continue;
            }
            SpeedType type = parseSpeedType(matcher.group(2));
            if (type == null) {
                continue;
            }
            SpeedEntry entry = new SpeedEntry();
            entry.setCharacter(character);
            entry.setType(type);
            entry.setBaseValue(amount);
            character.getSpeeds().add(entry);
        }
    }

    private SpeedType parseSpeedType(String value) {
        try {
            return SpeedType.valueOf(value.toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void applySenses(String raw, Character character) {
        if (raw.isBlank()) {
            return;
        }
        for (String segment : raw.split(",")) {
            String trimmed = segment.trim();
            Matcher amountMatcher = SENSE_AMOUNT.matcher(trimmed);
            if (!amountMatcher.find()) {
                continue;
            }
            Integer amount = PdfValueParsing.parseSignedInt(amountMatcher.group(1));
            if (amount == null) {
                // Regex-guarded to digits-only, but an absurdly long
                // digit string can still overflow int -- skip rather than
                // create an entry with a null base value.
                continue;
            }
            SenseType type = parseSenseType(trimmed);
            if (type == null) {
                // Any other segment (e.g. "Unknown 5 ft.") doesn't match a
                // known sense name and is ignored, per MUSYNC-101's AC.
                continue;
            }
            SenseEntry entry = new SenseEntry();
            entry.setCharacter(character);
            entry.setType(type);
            entry.setBaseValue(amount);
            character.getSenses().add(entry);
        }
    }

    private SenseType parseSenseType(String segment) {
        String upper = segment.toUpperCase();
        if (upper.startsWith("DARKVISION")) {
            return SenseType.DARKVISION;
        }
        if (upper.startsWith("BLINDSIGHT")) {
            return SenseType.BLINDSIGHT;
        }
        if (upper.startsWith("TRUESIGHT")) {
            return SenseType.TRUESIGHT;
        }
        if (upper.startsWith("TREMORSENSE")) {
            return SenseType.TREMORSENSE;
        }
        return null;
    }
}
