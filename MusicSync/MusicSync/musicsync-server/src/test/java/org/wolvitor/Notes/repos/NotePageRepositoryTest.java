package org.wolvitor.Notes.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.Notes.entities.NotePage;
import org.wolvitor.enums.NoteVisibility;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class NotePageRepositoryTest {

    @Autowired
    private NotePageRepository notePageRepository;

    private NotePage page(Long campaignId, Long ownerId, String title, Long parentPageId, int position, NoteVisibility visibility) {
        return notePageRepository.save(
                new NotePage(null, campaignId, ownerId, title, "content", parentPageId, position, visibility, Instant.now()));
    }

    @Test
    void findsAllPagesOwnedByAPlayerInACampaign() {
        page(1L, 5L, "Personal Root", null, 0, NoteVisibility.PRIVATE);
        page(1L, 6L, "Other Player Root", null, 0, NoteVisibility.PRIVATE);
        page(2L, 5L, "Other Campaign Root", null, 0, NoteVisibility.PRIVATE);

        List<NotePage> found = notePageRepository.findByCampaignIdAndOwnerId(1L, 5L);

        assertThat(found).hasSize(1);
        assertThat(found.get(0).getTitle()).isEqualTo("Personal Root");
    }

    @Test
    void findsOnlyPublicPagesForACampaignAcrossOwners() {
        page(1L, 5L, "Private", null, 0, NoteVisibility.PRIVATE);
        page(1L, 5L, "Public A", null, 1, NoteVisibility.PUBLIC);
        page(1L, 6L, "Public B", null, 0, NoteVisibility.PUBLIC);

        List<NotePage> found = notePageRepository.findByCampaignIdAndVisibility(1L, NoteVisibility.PUBLIC);

        assertThat(found).extracting(NotePage::getTitle).containsExactlyInAnyOrder("Public A", "Public B");
    }

    @Test
    void findsChildrenOfAParentPage() {
        NotePage parent = page(1L, 5L, "Parent", null, 0, NoteVisibility.PRIVATE);
        page(1L, 5L, "Child A", parent.getId(), 0, NoteVisibility.PRIVATE);
        page(1L, 5L, "Child B", parent.getId(), 1, NoteVisibility.PRIVATE);
        page(1L, 5L, "Unrelated Root", null, 1, NoteVisibility.PRIVATE);

        List<NotePage> found = notePageRepository.findByParentPageId(parent.getId());

        assertThat(found).hasSize(2);
    }

    @Test
    void findsTopLevelSiblingsForAnOwnerViaNullParent() {
        page(1L, 5L, "Root A", null, 0, NoteVisibility.PRIVATE);
        page(1L, 5L, "Root B", null, 1, NoteVisibility.PRIVATE);
        page(1L, 6L, "Other Owner Root", null, 0, NoteVisibility.PRIVATE);

        List<NotePage> found = notePageRepository.findByCampaignIdAndOwnerIdAndParentPageId(1L, 5L, null);

        assertThat(found).hasSize(2);
    }
}
