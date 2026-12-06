package org.wolvitor.CharacterSheet.pdfimport;

import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSString;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// D&D Beyond's PDF export has no catalog-level /AcroForm -- PDAcroForm /
// PDField (the usual PDFBox form API) sees nothing on those real files.
// These fixtures build /Widget annotations directly on a page, the same
// shape the real exports actually have, without needing a real PDF.
class PdfFormFieldsTest {

    private PDAnnotationWidget widget(String name, String value) {
        PDAnnotationWidget widget = new PDAnnotationWidget();
        widget.setRectangle(new PDRectangle(0, 0, 10, 10));
        widget.getCOSObject().setItem(COSName.T, new COSString(name));
        if (value != null) {
            widget.getCOSObject().setItem(COSName.V, new COSString(value));
        }
        return widget;
    }

    @Test
    void readsANamedFieldsValueFromAPageAnnotation() throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            page.setAnnotations(List.of(widget("CharacterName", "Gordon Tumbleweed")));

            Map<String, String> fields = PdfFormFields.read(document);

            assertThat(fields).containsEntry("CharacterName", "Gordon Tumbleweed");
        }
    }

    @Test
    void trimsWhitespaceFromBothFieldNamesAndValues() throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            page.setAnnotations(List.of(widget("Stealth  ", "  -2 ")));

            Map<String, String> fields = PdfFormFields.read(document);

            assertThat(fields).containsEntry("Stealth", "-2");
            assertThat(fields).doesNotContainKey("Stealth  ");
        }
    }

    @Test
    void aFieldWithNoValueReadsAsAnEmptyStringNeverNull() throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            page.setAnnotations(List.of(widget("CurrentHP", null)));

            Map<String, String> fields = PdfFormFields.read(document);

            assertThat(fields.get("CurrentHP")).isEmpty();
        }
    }

    @Test
    void aFieldNameRepeatedOnMultiplePagesWithTheSameValueIsDeduplicated() throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage page1 = new PDPage();
            document.addPage(page1);
            page1.setAnnotations(List.of(widget("CLASS  LEVEL", "Cleric 5 / Warlock 5")));
            PDPage page2 = new PDPage();
            document.addPage(page2);
            page2.setAnnotations(List.of(widget("CLASS  LEVEL", "Cleric 5 / Warlock 5")));

            Map<String, String> fields = PdfFormFields.read(document);

            assertThat(fields).hasSize(1);
            assertThat(fields).containsEntry("CLASS  LEVEL", "Cleric 5 / Warlock 5");
        }
    }

    @Test
    void aRepeatedFieldNamePrefersTheNonBlankValueWhenTheBlankCopyComesFirst() throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage blankPage = new PDPage();
            document.addPage(blankPage);
            blankPage.setAnnotations(List.of(widget("Eq Weight26", "")));
            PDPage filledPage = new PDPage();
            document.addPage(filledPage);
            filledPage.setAnnotations(List.of(widget("Eq Weight26", "--")));

            Map<String, String> fields = PdfFormFields.read(document);

            assertThat(fields).containsEntry("Eq Weight26", "--");
        }
    }

    @Test
    void aRepeatedFieldNamePrefersTheNonBlankValueWhenTheBlankCopyComesSecond() throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage filledPage = new PDPage();
            document.addPage(filledPage);
            filledPage.setAnnotations(List.of(widget("Eq Weight26", "--")));
            PDPage blankPage = new PDPage();
            document.addPage(blankPage);
            blankPage.setAnnotations(List.of(widget("Eq Weight26", "")));

            Map<String, String> fields = PdfFormFields.read(document);

            assertThat(fields).containsEntry("Eq Weight26", "--");
        }
    }

    @Test
    void aCosNameValuedCheckboxWidgetReadsItsName() throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            PDAnnotationWidget widget = new PDAnnotationWidget();
            widget.setRectangle(new PDRectangle(0, 0, 10, 10));
            widget.getCOSObject().setItem(COSName.T, new COSString("Inspiration"));
            widget.getCOSObject().setItem(COSName.V, COSName.YES);
            page.setAnnotations(List.of(widget));

            Map<String, String> fields = PdfFormFields.read(document);

            assertThat(fields).containsEntry("Inspiration", "Yes");
        }
    }

    @Test
    void aCosNameOffValuedCheckboxWidgetReadsAsBlankNotAsTheLiteralOffText() throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            PDAnnotationWidget widget = new PDAnnotationWidget();
            widget.setRectangle(new PDRectangle(0, 0, 10, 10));
            widget.getCOSObject().setItem(COSName.T, new COSString("Inspiration"));
            widget.getCOSObject().setItem(COSName.V, COSName.Off);
            page.setAnnotations(List.of(widget));

            Map<String, String> fields = PdfFormFields.read(document);

            assertThat(fields.get("Inspiration")).isEmpty();
        }
    }

    @Test
    void anAnnotationThatIsNotAWidgetIsIgnored() throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            PDAnnotationLink link = new PDAnnotationLink();
            link.setRectangle(new PDRectangle(0, 0, 10, 10));
            link.getCOSObject().setItem(COSName.T, new COSString("NotAField"));
            page.setAnnotations(List.<PDAnnotation>of(link));

            Map<String, String> fields = PdfFormFields.read(document);

            assertThat(fields).isEmpty();
        }
    }
}
