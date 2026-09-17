package org.wolvitor.CharacterSheet.pdfimport;

import org.wolvitor.CharacterSheet.entities.Character;

// Flags an imported character for manual review and appends a note to its
// reason ("; "-separated), keeping the notes earlier importers wrote.
public final class ManualReviewNotes {

    private ManualReviewNotes() {
    }

    public static void flag(Character character, String note) {
        character.setManualReview(true);
        String existing = character.getManualReviewReason();
        character.setManualReviewReason(existing == null || existing.isBlank() ? note : existing + "; " + note);
    }
}
