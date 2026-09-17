package org.wolvitor.CharacterSheet.pdfimport;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;

import static org.assertj.core.api.Assertions.assertThat;

class ManualReviewNotesTest {

    @Test
    void theFirstNoteBecomesTheReason() {
        Character character = new Character();

        ManualReviewNotes.flag(character, "First");

        assertThat(character.isManualReview()).isTrue();
        assertThat(character.getManualReviewReason()).isEqualTo("First");
    }

    @Test
    void laterNotesAreAppended() {
        Character character = new Character();
        character.setManualReviewReason("  ");
        ManualReviewNotes.flag(character, "First");

        ManualReviewNotes.flag(character, "Second");

        assertThat(character.getManualReviewReason()).isEqualTo("First; Second");
    }
}
