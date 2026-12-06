package org.wolvitor.CharacterSheet.pdfimport;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.pdfimport.FeatsBlockParser.ParsedFeat;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Feats D12, A1: the FEATS block of the D&D Beyond export.
class FeatsBlockParserTest {

    // The spec's ground truth (spec "PDF import"), with the spec's "·".
    private static final String SPEC_GORDON = String.join("\n",
            "=== FEATS ===",
            "* Resilient · PHB 168",
            "Increase the chosen ability score by 1 ...",
            "   | Constitution ·",
            "Increase your CON score by 1 ...",
            "* Ability Score Improvement · PHB-2024 202",
            "* Mobile · PHB 168",
            "* Halfling Origin ·",
            "* Tines tadellose Teestube - Spy ·",
            "* Tough · PHB-2024 202");

    // What PdfFormFields + SubclassLineParser.featuresText really produce for
    // GordonTumbleweed.pdf (A1): "•" (U+2022), trailing spaces, blank lines.
    private static final String REAL_GORDON = String.join("\n",
            "=== FEATS === ",
            "",
            "* Resilient • PHB 168 ",
            "Increase the chosen ability score by 1 and you gain proficiency in saving throws using the chosen ability. ",
            "",
            "   | Constitution •  ",
            "Increase your CON score by 1 and you gain proficiency in CON saving throws. ",
            "",
            "* Ability Score Improvement • PHB-2024 202 ",
            "Increase one ability score by 2 or two ability scores by 1. ",
            "",
            "* Mobile • PHB 168 ",
            "Your speed increases by 10 feet.",
            "* Halfling Origin •  ",
            "",
            "* Tines tadellose Teestube - Spy •  ",
            "",
            "* Tough • PHB-2024 202 ",
            "When you take this feat, your HP maximum increases by 20.");

    private static final List<String> GORDON_FEATS = List.of("Resilient", "Ability Score Improvement", "Mobile",
            "Halfling Origin", "Tines tadellose Teestube - Spy", "Tough");

    @Test
    void readsEveryFeatInOrderWithItsPickLines() { // D12
        List<ParsedFeat> feats = FeatsBlockParser.parse(SPEC_GORDON);

        assertThat(feats).extracting(ParsedFeat::name).containsExactlyElementsOf(GORDON_FEATS);
        assertThat(feats.get(0).pickLines()).containsExactly("Constitution");
        assertThat(feats.subList(1, feats.size())).allSatisfy(feat -> assertThat(feat.pickLines()).isEmpty());
    }

    @Test
    void readsTheRealSheetsBulletSeparatorAndSkipsBodyText() { // A1 [mutate]
        List<ParsedFeat> feats = FeatsBlockParser.parse(REAL_GORDON);

        assertThat(feats).extracting(ParsedFeat::name).containsExactlyElementsOf(GORDON_FEATS);
        assertThat(feats.get(0).pickLines()).containsExactly("Constitution");
    }

    @Test
    void readsEveryFeatsBlockWhenTheHeaderRepeats() { // D12 [mutate]
        String text = String.join("\n",
                "=== FEATS ===",
                "* Alert · PHB 165",
                "=== WIZARD FEATURES ===",
                "* Arcane Recovery · PHB 115",
                "| Not A Feat Pick",
                "=== FEATS ===",
                "* Magic Initiate · PHB-2024 201",
                "   | Wizard ·",
                "Body text between the pick lines.",
                "   | Fire Bolt · a cantrip",
                "   | Light ·",
                "=== SPECIES TRAITS ===",
                "* Lucky · BR 28");

        List<ParsedFeat> feats = FeatsBlockParser.parse(text);

        assertThat(feats).extracting(ParsedFeat::name).containsExactly("Alert", "Magic Initiate");
        assertThat(feats.get(0).pickLines()).isEmpty();
        assertThat(feats.get(1).pickLines()).containsExactly("Wizard", "Fire Bolt", "Light");
    }

    @Test
    void aPickLineBeforeAnyFeatIsIgnoredAndANameWithoutSeparatorIsWhole() { // D12
        String text = String.join("\n",
                "=== FEATS ===",
                "| Orphan ·",
                "* Tavern Brawler",
                "| Strength");

        List<ParsedFeat> feats = FeatsBlockParser.parse(text);

        assertThat(feats).extracting(ParsedFeat::name).containsExactly("Tavern Brawler");
        assertThat(feats.get(0).pickLines()).containsExactly("Strength");
    }

    @Test
    void noFeatsBlockMeansNoFeats() { // D12: Ivy and SecondSheet have none
        assertThat(FeatsBlockParser.parse(null)).isEmpty();
        assertThat(FeatsBlockParser.parse("  ")).isEmpty();
        assertThat(FeatsBlockParser.parse("=== CLERIC FEATURES ===\n* Divine Domain · PHB 58\n| Life Domain")).isEmpty();
    }

    @Test
    void theRealPdfsMatchTheSpec() throws IOException { // D12, A1
        assertThat(FeatsBlockParser.parse(featuresTextOf("GordonTumbleweed.pdf")))
                .extracting(ParsedFeat::name).containsExactlyElementsOf(GORDON_FEATS);
        assertThat(FeatsBlockParser.parse(featuresTextOf("GordonTumbleweed.pdf")).get(0).pickLines())
                .containsExactly("Constitution");
        assertThat(FeatsBlockParser.parse(featuresTextOf("Ivy.pdf"))).isEmpty();
        assertThat(FeatsBlockParser.parse(featuresTextOf("SecondSheet.pdf"))).isEmpty();
    }

    private String featuresTextOf(String file) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/character-sheets/" + file);
             PDDocument document = PDDocument.load(in)) {
            return SubclassLineParser.featuresText(PdfFormFields.read(document));
        }
    }
}
