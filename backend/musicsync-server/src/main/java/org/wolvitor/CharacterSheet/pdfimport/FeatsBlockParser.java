package org.wolvitor.CharacterSheet.pdfimport;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

// Feats D12: every "=== FEATS ===" block of the FeaturesTraits text (the
// header can repeat), up to the next "===" header. A "* <name> · <source>"
// line is one feat; the "| <value> · ..." lines after it, up to the next "*"
// or "===" line, are its pick lines. Body text is skipped. Names and values
// are the text before the first separator, trimmed, otherwise verbatim.
public final class FeatsBlockParser {

    private static final Pattern FEATS_HEADER = Pattern.compile("^===\\s*FEATS\\s*===$", Pattern.CASE_INSENSITIVE);
    private static final Pattern ANY_HEADER = Pattern.compile("^===.*===$");
    // A1: the spec's sample shows "·" (U+00B7); PDFBox decodes the real
    // sheets' separator as "•" (U+2022). Either ends a name or a value.
    private static final Pattern SEPARATOR = Pattern.compile("[\\u00B7\\u2022]");

    public record ParsedFeat(String name, List<String> pickLines) {
    }

    private FeatsBlockParser() {
    }

    public static List<ParsedFeat> parse(String featuresText) {
        List<ParsedFeat> feats = new ArrayList<>();
        if (featuresText == null || featuresText.isBlank()) {
            return feats;
        }
        boolean inBlock = false;
        String name = null;
        List<String> pickLines = null;
        for (String raw : featuresText.split("\\R")) {
            String line = raw.trim();
            if (ANY_HEADER.matcher(line).matches()) {
                addIfOpen(feats, name, pickLines);
                name = null;
                inBlock = FEATS_HEADER.matcher(line).matches();
                continue;
            }
            if (!inBlock) {
                continue;
            }
            if (line.startsWith("* ")) {
                addIfOpen(feats, name, pickLines);
                String parsed = beforeSeparator(line.substring(2));
                name = parsed.isEmpty() ? null : parsed;
                pickLines = new ArrayList<>();
                continue;
            }
            if (line.startsWith("|") && name != null) {
                String value = beforeSeparator(line.substring(1));
                if (!value.isEmpty()) {
                    pickLines.add(value);
                }
            }
        }
        addIfOpen(feats, name, pickLines);
        return feats;
    }

    private static String beforeSeparator(String text) {
        return SEPARATOR.split(text, 2)[0].trim();
    }

    private static void addIfOpen(List<ParsedFeat> feats, String name, List<String> pickLines) {
        if (name != null) {
            feats.add(new ParsedFeat(name, List.copyOf(pickLines)));
        }
    }
}
