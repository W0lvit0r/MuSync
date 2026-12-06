package org.wolvitor.CharacterSheet.pdfimport;

// Shared numeric-parsing helpers for the PDF export's two recurring value
// shapes: a signed integer ("+4", "-2", "83") and a weight ("200 lb.",
// "--" meaning none). Every importer that needs either shape uses these
// rather than a bespoke Integer.parseInt call.
public final class PdfValueParsing {

    private PdfValueParsing() {
    }

    // Blank/null means "not provided" -- null, not 0; callers decide
    // their own default (e.g. CurrentHP falls back to MaxHP, everything
    // else just stays null). A leading "+" is stripped before parsing,
    // since Integer.parseInt rejects it. Non-numeric text (e.g. the
    // "(Milestone)" experience-points field, if ever passed here by
    // mistake) returns null instead of throwing.
    public static Integer parseSignedInt(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        String normalized = trimmed.startsWith("+") ? trimmed.substring(1) : trimmed;
        try {
            return Integer.parseInt(normalized);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // A literal "--" (used for TempHP and several weight fields to mean
    // "none") and a blank/null value both normalize to 0; anything else
    // is parsed as a plain, optionally " lb."-suffixed, integer.
    public static int parseWeightOrZero(String value) {
        if (value == null) {
            return 0;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty() || trimmed.equals("--")) {
            return 0;
        }
        String withoutSuffix = trimmed.endsWith(" lb.")
                ? trimmed.substring(0, trimmed.length() - 4)
                : trimmed;
        Integer parsed = parseSignedInt(withoutSuffix);
        return parsed == null ? 0 : parsed;
    }
}
