package org.wolvitor.CharacterSheet.pdfimport;

import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSString;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

// D&D Beyond's PDF export has no catalog-level /AcroForm -- PDAcroForm /
// PDField (the usual PDFBox form API) sees nothing on these files. The
// field data still exists as /Widget annotations sitting directly on each
// page, with /T (name) and /V (value) set on the annotation dictionary
// itself. This reads those directly instead. See the design doc's
// "Ground truth" section for how this was confirmed against three real
// D&D Beyond exports.
public class PdfFormFields {

    private PdfFormFields() {
    }

    public static Map<String, String> read(PDDocument document) throws IOException {
        Map<String, String> fields = new HashMap<>();
        for (PDPage page : document.getPages()) {
            for (PDAnnotation annotation : page.getAnnotations()) {
                COSDictionary dict = annotation.getCOSObject();
                if (!COSName.WIDGET.equals(dict.getCOSName(COSName.SUBTYPE))) {
                    continue;
                }
                String name = stringValue(dict.getDictionaryObject(COSName.T));
                if (name == null) {
                    continue;
                }
                name = name.trim();
                if (name.isEmpty()) {
                    continue;
                }
                String value = stringValue(dict.getDictionaryObject(COSName.V));
                String trimmedValue = value == null ? "" : value.trim();
                // A field name can repeat across pages (running headers,
                // duplicated template rows for repeating inventory
                // sections). Confirmed against real exports: duplicates
                // usually carry an identical value, but a repeating-row
                // template page can also leave its copy blank while a
                // different page's copy is actually filled in -- so the
                // first NON-BLANK value seen wins, regardless of page
                // order, rather than "last write wins".
                fields.merge(name, trimmedValue, (existing, incoming) -> existing.isBlank() ? incoming : existing);
            }
        }
        return fields;
    }

    private static String stringValue(COSBase base) {
        if (base instanceof COSString cosString) {
            return cosString.getString();
        }
        // A checkbox/radio-style widget can carry a COSName value instead
        // (e.g. /Off, /Yes) rather than a COSString -- none of the three
        // real sample PDFs use this shape, but treat it as a real value
        // when present. "/Off" is the PDF convention for "unchecked", so
        // it's treated the same as absent (null), same as today's
        // behavior for a missing value.
        if (base instanceof COSName cosName) {
            return "Off".equals(cosName.getName()) ? null : cosName.getName();
        }
        return null;
    }
}
