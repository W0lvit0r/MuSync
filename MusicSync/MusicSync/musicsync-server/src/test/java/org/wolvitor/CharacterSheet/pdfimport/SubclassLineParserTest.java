package org.wolvitor.CharacterSheet.pdfimport;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SubclassLineParserTest {

    private static final String GORDON_LIKE = String.join("\n",
            "=== CLERIC FEATURES ===",
            "* Spellcasting · PHB 58 You can cast prepared cleric spells.",
            "* Divine Domain · PHB 58 You choose a divine domain.",
            "| Life Domain (Nox)",
            "* Divine Order (Nox) · You have dedicated yourself.",
            "| Protector · Trained for battle.",
            "=== WARLOCK FEATURES ===",
            "* Otherworldly Patron · PHB 107 You have struck a bargain.",
            "| The Undead",
            "=== LIGHTFOOT HALFLING SPECIES TRAITS ===",
            "* Lucky · BR 28");

    @Test
    void findsTheSubclassLineUnderTheSelectionFeatureOfTheRightClassBlock() {
        assertThat(SubclassLineParser.find(GORDON_LIKE, "Cleric", "Divine Domain")).contains("Life Domain (Nox)");
        assertThat(SubclassLineParser.find(GORDON_LIKE, "Warlock", "Otherworldly Patron")).contains("The Undead");
    }

    @Test
    void keepsTheNameVerbatimIncludingTheSourceTag() {
        assertThat(SubclassLineParser.find(GORDON_LIKE, "cleric", "divine domain")).contains("Life Domain (Nox)");
    }

    @Test
    void doesNotLookInAnotherClassBlock() {
        assertThat(SubclassLineParser.find(GORDON_LIKE, "Warlock", "Divine Domain")).isEmpty();
    }

    @Test
    void requiresAWordBoundaryAfterTheFeatureName() {
        String text = "=== CLERIC FEATURES ===\n* Divine Domains Extra · x\n| Wrong";
        assertThat(SubclassLineParser.find(text, "Cleric", "Divine Domain")).isEmpty();
    }

    @Test
    void stopsAtTheNextFeatureLine() {
        String text = "=== MONK FEATURES ===\n* Monastic Tradition · PHB 78\n* Deflect Missiles · PHB 78\n| 1 Reaction";
        assertThat(SubclassLineParser.find(text, "Monk", "Monastic Tradition")).isEmpty();
    }

    // The real sheets put the selection feature's rules text between its
    // "* " line and the "| " choice line.
    @Test
    void skipsBodyTextBeforeThePipeLine() {
        String text = String.join("\n",
                "=== CLERIC FEATURES ===",
                "* Divine Domain · PHB 58",
                "Choose one domain related to your deity.",
                "",
                "Your choice grants you domain spells.",
                "| X");
        assertThat(SubclassLineParser.find(text, "Cleric", "Divine Domain")).contains("X");
    }

    @Test
    void bodyTextThenAnotherFeatureMeansNoChoice() {
        String text = String.join("\n",
                "=== CLERIC FEATURES ===",
                "* Divine Domain · PHB 58",
                "Choose one domain related to your deity.",
                "* Other · PHB 59",
                "| Y");
        assertThat(SubclassLineParser.find(text, "Cleric", "Divine Domain")).isEmpty();
    }

    // The selection feature is the last in its class block: a "| " line
    // under the next header belongs to that block, not to this choice.
    @Test
    void stopsAtTheNextHeader() {
        String text = String.join("\n",
                "=== CLERIC FEATURES ===",
                "* Divine Domain · PHB 58",
                "Choose one domain related to your deity.",
                "=== LIGHTFOOT HALFLING SPECIES TRAITS ===",
                "| Z");
        assertThat(SubclassLineParser.find(text, "Cleric", "Divine Domain")).isEmpty();
    }

    @Test
    void missingBlockOrFieldsYieldNothing() {
        assertThat(SubclassLineParser.find("", "Cleric", "Divine Domain")).isEmpty();
        assertThat(SubclassLineParser.featuresText(Map.of())).isEmpty();
    }

    @Test
    void joinsTheSixFeatureFieldsInOrder() {
        assertThat(SubclassLineParser.featuresText(Map.of("FeaturesTraits2", "b", "FeaturesTraits1", "a")))
                .isEqualTo("a\nb");
    }

    // The three real sample sheets (spec fixture table).
    @Test
    void readsTheRealSampleSheets() throws IOException {
        String gordon = SubclassLineParser.featuresText(fields("GordonTumbleweed.pdf"));
        assertThat(SubclassLineParser.find(gordon, "Cleric", "Divine Domain")).contains("Life Domain (Nox)");
        assertThat(SubclassLineParser.find(gordon, "Warlock", "Otherworldly Patron")).contains("The Undead");

        String ivy = SubclassLineParser.featuresText(fields("Ivy.pdf"));
        assertThat(SubclassLineParser.find(ivy, "Monk", "Monastic Tradition")).contains("Way of Bittersweet Exchange");

        String second = SubclassLineParser.featuresText(fields("SecondSheet.pdf"));
        assertThat(SubclassLineParser.find(second, "Barbarian", "Primal Path")).isEmpty();
    }

    private Map<String, String> fields(String file) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/character-sheets/" + file);
             PDDocument document = PDDocument.load(in)) {
            return PdfFormFields.read(document);
        }
    }
}
