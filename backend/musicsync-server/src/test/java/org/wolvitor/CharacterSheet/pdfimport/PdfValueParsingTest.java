package org.wolvitor.CharacterSheet.pdfimport;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PdfValueParsingTest {

    @Test
    void parsesAPlusPrefixedIntAsPositive() {
        assertThat(PdfValueParsing.parseSignedInt("+8")).isEqualTo(8);
    }

    @Test
    void parsesAMinusPrefixedIntAsNegative() {
        assertThat(PdfValueParsing.parseSignedInt("-2")).isEqualTo(-2);
    }

    @Test
    void parsesAPlainUnsignedInt() {
        assertThat(PdfValueParsing.parseSignedInt("83")).isEqualTo(83);
    }

    @Test
    void blankOrNullReturnsNull() {
        assertThat(PdfValueParsing.parseSignedInt("")).isNull();
        assertThat(PdfValueParsing.parseSignedInt("   ")).isNull();
        assertThat(PdfValueParsing.parseSignedInt(null)).isNull();
    }

    @Test
    void nonNumericTextReturnsNullRatherThanThrowing() {
        assertThat(PdfValueParsing.parseSignedInt("(Milestone)")).isNull();
    }

    @Test
    void weightStripsTheLbSuffix() {
        assertThat(PdfValueParsing.parseWeightOrZero("200 lb.")).isEqualTo(200);
    }

    @Test
    void weightBlankOrDoubleDashIsZero() {
        assertThat(PdfValueParsing.parseWeightOrZero("")).isZero();
        assertThat(PdfValueParsing.parseWeightOrZero(null)).isZero();
        assertThat(PdfValueParsing.parseWeightOrZero("--")).isZero();
    }

    @Test
    void weightWithoutASuffixParsesPlainly() {
        assertThat(PdfValueParsing.parseWeightOrZero("40")).isEqualTo(40);
    }
}
