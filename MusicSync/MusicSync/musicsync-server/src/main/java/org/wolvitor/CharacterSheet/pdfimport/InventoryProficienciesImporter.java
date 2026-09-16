package org.wolvitor.CharacterSheet.pdfimport;

import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class InventoryProficienciesImporter {

    // Generous upper bound for the open-ended "Eq Name{n}" / "Attuned
    // Name{n}" repeating rows -- real exports have been seen up to index
    // 55; this comfortably covers a much larger inventory without needing
    // to introspect which indices actually exist in a given PDF.
    private static final int MAX_ROW_INDEX = 200;

    private static final Pattern SECTION_HEADER = Pattern.compile("===\\s*([A-Z ]+?)\\s*===");

    public void apply(Map<String, String> fields, Character character) {
        character.setCopper(PdfValueParsing.parseSignedInt(fields.getOrDefault("CP", "")));
        character.setSilver(PdfValueParsing.parseSignedInt(fields.getOrDefault("SP", "")));
        character.setGold(PdfValueParsing.parseSignedInt(fields.getOrDefault("GP", "")));
        character.setElectrum(PdfValueParsing.parseSignedInt(fields.getOrDefault("EP", "")));
        character.setPlatinum(PdfValueParsing.parseSignedInt(fields.getOrDefault("PP", "")));

        character.setCarriedWeight(PdfValueParsing.parseWeightOrZero(fields.getOrDefault("Weight Carried", "")));
        character.setEncumberedWeight(PdfValueParsing.parseWeightOrZero(fields.getOrDefault("Encumbered", "")));
        character.setPushWeight(PdfValueParsing.parseWeightOrZero(fields.getOrDefault("PushDragLift", "")));

        character.setItems(flattenRows(fields, "Eq Name", "Eq Qty", "Eq Weight"));
        character.setAttunedItems(flattenAttunedRows(fields));

        applyProficienciesLang(fields.getOrDefault("ProficienciesLang", ""), character);
    }

    private String flattenRows(Map<String, String> fields, String namePrefix, String qtyPrefix, String weightPrefix) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i <= MAX_ROW_INDEX; i++) {
            String name = fields.getOrDefault(namePrefix + i, "");
            if (name.isBlank()) {
                continue;
            }
            String qty = fields.getOrDefault(qtyPrefix + i, "");
            String weight = fields.getOrDefault(weightPrefix + i, "");
            appendRow(result, name, qty, weight);
        }
        return result.toString();
    }

    private String flattenAttunedRows(Map<String, String> fields) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i <= MAX_ROW_INDEX; i++) {
            String name = fields.getOrDefault("Attuned Name" + i, "");
            if (name.isBlank()) {
                continue;
            }
            String qty = fields.getOrDefault("Attuned Qty" + i, "");
            // One confirmed sample names this field "AttunedWeight3" (no
            // space) instead of "Attuned Weight3" -- try the normal
            // spaced form first, falling back to the no-space form.
            String weight = fields.getOrDefault("Attuned Weight" + i, "");
            if (weight.isBlank()) {
                weight = fields.getOrDefault("AttunedWeight" + i, "");
            }
            appendRow(result, name, qty, weight);
        }
        return result.toString();
    }

    private void appendRow(StringBuilder result, String name, String qty, String weight) {
        if (!result.isEmpty()) {
            result.append("; ");
        }
        result.append(name.trim());
        if (!qty.isBlank()) {
            result.append(" x").append(qty.trim());
        }
        if (!weight.isBlank()) {
            result.append(" (").append(weight.trim()).append(")");
        }
    }

    // MUSYNC-120: the blob's four sections are parsed into typed sets
    // rather than kept as raw strings (MUSYNC-119's Character fields).
    // ARMOR/TOOLS/LANGUAGES entries never contain an internal comma, so a
    // plain comma split is enough; WEAPONS is the exception (see
    // parseWeaponsSection). D&D Beyond hard-truncates this whole blob
    // once a character has enough proficiencies, with no marker in the
    // file -- the only signal is the LAST entry of the LAST section
    // failing to match a known value. An unmatched entry anywhere else
    // (not last) just means the epic's fixed enum doesn't cover that
    // real-world value (e.g. "Herbalism Kit" -- confirmed against a real
    // sample) and is skipped silently, matching BattleDefensesImporter's
    // precedent for an unmatched Defendable token.
    private void applyProficienciesLang(String raw, Character character) {
        character.setArmorProficiencies(new HashSet<>());
        character.setWeaponProficiencies(new HashSet<>());
        character.setToolProficiencies(new HashSet<>());
        character.setLanguages(new HashSet<>());
        if (raw.isBlank()) {
            return;
        }

        List<String[]> sections = new ArrayList<>();
        Matcher matcher = SECTION_HEADER.matcher(raw);
        int previousHeaderEnd = -1;
        String previousHeaderName = null;
        while (matcher.find()) {
            if (previousHeaderName != null) {
                sections.add(new String[]{previousHeaderName, raw.substring(previousHeaderEnd, matcher.start()).trim()});
            }
            previousHeaderName = matcher.group(1).trim();
            previousHeaderEnd = matcher.end();
        }
        if (previousHeaderName != null) {
            sections.add(new String[]{previousHeaderName, raw.substring(previousHeaderEnd).trim()});
        }

        for (int i = 0; i < sections.size(); i++) {
            String headerName = sections.get(i)[0];
            String content = sections.get(i)[1];
            boolean isFinalSection = i == sections.size() - 1;
            switch (headerName) {
                case "ARMOR" -> character.setArmorProficiencies(
                        parseSimpleSection(content, ArmorProficiency::fromDisplayName, isFinalSection, character, "ARMOR"));
                case "WEAPONS" -> character.setWeaponProficiencies(parseWeaponsSection(content, isFinalSection, character));
                case "TOOLS" -> character.setToolProficiencies(
                        parseSimpleSection(content, ToolProficiency::fromDisplayName, isFinalSection, character, "TOOLS"));
                case "LANGUAGES" -> character.setLanguages(
                        parseSimpleSection(content, Language::fromDisplayName, isFinalSection, character, "LANGUAGES"));
                default -> { /* unrecognized section header -- ignored */ }
            }
        }
    }

    // ARMOR/TOOLS/LANGUAGES: a plain comma split (kept with limit -1 so a
    // dangling trailing comma shows up as its own empty final token,
    // rather than being silently dropped by the default split behavior).
    private <T extends Enum<T>> Set<T> parseSimpleSection(
            String content, Function<String, Optional<T>> lookup, boolean isFinalSection,
            Character character, String sectionLabel) {
        Set<T> result = new HashSet<>();
        if (content.isBlank()) {
            return result;
        }
        String[] rawEntries = content.split(",", -1);
        for (int i = 0; i < rawEntries.length; i++) {
            String token = rawEntries[i].trim();
            boolean isLastToken = isFinalSection && i == rawEntries.length - 1;
            Optional<T> match = token.isEmpty() ? Optional.empty() : lookup.apply(token);
            if (match.isPresent()) {
                result.add(match.get());
            } else if (isLastToken) {
                flagTruncated(character, sectionLabel, token);
            }
            // else: unmatched and not the final entry -- the epic's fixed
            // enum doesn't cover this real value; skip it silently.
        }
        return result;
    }

    // WEAPONS: several display names contain an internal comma by PHB
    // convention (the light/hand/heavy crossbows) -- greedily phrase-match
    // the full known name list, longest first, against the front of what's
    // left, rather than splitting on every comma.
    private Set<WeaponProficiency> parseWeaponsSection(String content, boolean isFinalSection, Character character) {
        Set<WeaponProficiency> result = new HashSet<>();
        if (content.isBlank()) {
            return result;
        }
        List<WeaponProficiency> phrasesLongestFirst = WeaponProficiency.byDescendingDisplayNameLength();
        String remaining = content.trim();
        while (!remaining.isEmpty()) {
            WeaponProficiency matched = null;
            boolean danglingCommaAfterMatch = false;
            for (WeaponProficiency candidate : phrasesLongestFirst) {
                String phrase = candidate.getDisplayName();
                if (remaining.length() < phrase.length()
                        || !remaining.regionMatches(true, 0, phrase, 0, phrase.length())) {
                    continue;
                }
                boolean atEnd = remaining.length() == phrase.length();
                boolean followedByComma = !atEnd && remaining.charAt(phrase.length()) == ',';
                if (!atEnd && !followedByComma) {
                    continue;
                }
                matched = candidate;
                if (atEnd) {
                    remaining = "";
                } else {
                    String after = remaining.substring(phrase.length() + 1).trim();
                    danglingCommaAfterMatch = after.isEmpty();
                    remaining = after;
                }
                break;
            }
            if (matched != null) {
                result.add(matched);
                if (isFinalSection && danglingCommaAfterMatch) {
                    flagTruncated(character, "WEAPONS", "");
                }
                continue;
            }
            int commaIndex = remaining.indexOf(',');
            String orphan = commaIndex < 0 ? remaining : remaining.substring(0, commaIndex);
            remaining = commaIndex < 0 ? "" : remaining.substring(commaIndex + 1).trim();
            if (isFinalSection && remaining.isEmpty()) {
                flagTruncated(character, "WEAPONS", orphan.trim());
            }
            // else: unmatched and more content follows -- skip it silently,
            // same rule as the simple sections above.
        }
        return result;
    }

    private void flagTruncated(Character character, String sectionLabel, String fragment) {
        character.setManualReview(true);
        String addition = "ProficienciesLang appears truncated: unrecognized trailing " + sectionLabel
                + " fragment \"" + fragment + "\"";
        String existing = character.getManualReviewReason();
        character.setManualReviewReason(existing == null || existing.isBlank() ? addition : existing + "; " + addition);
    }
}
