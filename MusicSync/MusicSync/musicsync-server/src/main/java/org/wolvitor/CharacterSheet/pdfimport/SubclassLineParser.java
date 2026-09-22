package org.wolvitor.CharacterSheet.pdfimport;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Subclasses spec D16: the D&D Beyond export lists a class's features under
// "=== <CLASS> FEATURES ===", and the chosen subclass as the "| ..." line
// right after the class's Subclass Selection feature ("* Divine Domain").
// The name is returned verbatim -- "(Nox)" is part of it.
public final class SubclassLineParser {

    private static final Pattern CLASS_HEADER = Pattern.compile("^===\\s*(.+?)\\s+FEATURES\\s*===$", Pattern.CASE_INSENSITIVE);
    private static final Pattern ANY_HEADER = Pattern.compile("^===.*===$");
    private static final int NAME_MAX_LENGTH = 120;

    private SubclassLineParser() {
    }

    public static String featuresText(Map<String, String> fields) {
        List<String> parts = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            String value = fields.get("FeaturesTraits" + i);
            if (value != null && !value.isBlank()) {
                parts.add(value);
            }
        }
        return String.join("\n", parts);
    }

    public static Optional<String> find(String featuresText, String entryName, String selectionFeatureName) {
        if (featuresText == null || featuresText.isBlank() || entryName == null || selectionFeatureName == null) {
            return Optional.empty();
        }
        String[] lines = featuresText.split("\\R");
        int blockStart = -1;
        for (int i = 0; i < lines.length; i++) {
            Matcher header = CLASS_HEADER.matcher(lines[i].trim());
            if (header.matches() && header.group(1).trim().equalsIgnoreCase(entryName.trim())) {
                blockStart = i + 1;
                break;
            }
        }
        if (blockStart < 0) {
            return Optional.empty();
        }
        String wanted = selectionFeatureName.trim().toLowerCase(Locale.ROOT);
        for (int i = blockStart; i < lines.length; i++) {
            String line = lines[i].trim();
            if (ANY_HEADER.matcher(line).matches()) {
                return Optional.empty();
            }
            if (!line.startsWith("* ")) {
                continue;
            }
            String rest = line.substring(2).trim();
            if (!rest.toLowerCase(Locale.ROOT).startsWith(wanted)) {
                continue;
            }
            if (rest.length() > wanted.length() && Character.isLetter(rest.charAt(wanted.length()))) {
                continue;
            }
            return pipeLineAfter(lines, i);
        }
        return Optional.empty();
    }

    // On the real sheets, a selection feature's own descriptive paragraph
    // (its rules text, sometimes several lines with blank separators)
    // sits between the "* Divine Domain" header line and its "| Life
    // Domain (Nox)" choice line -- the test's synthetic GORDON_LIKE fixture
    // has no such body text, so this only shows up against the real PDFs.
    // Skip blank and plain body-text lines; stop at the next feature ("*
    // ") or class/section header, which means no choice was recorded.
    private static Optional<String> pipeLineAfter(String[] lines, int index) {
        for (int j = index + 1; j < lines.length; j++) {
            String next = lines[j].trim();
            if (next.isEmpty()) {
                continue;
            }
            if (next.startsWith("|")) {
                String name = next.substring(1).trim();
                if (name.isEmpty()) {
                    return Optional.empty();
                }
                return Optional.of(name.length() > NAME_MAX_LENGTH ? name.substring(0, NAME_MAX_LENGTH) : name);
            }
            if (next.startsWith("* ") || ANY_HEADER.matcher(next).matches()) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }
}
