package org.wolvitor.ConsentSheet.services;

import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.wolvitor.ConsentSheet.entities.ConsentItem;
import org.wolvitor.ConsentSheet.entities.ConsentSelection;
import org.wolvitor.ConsentSheet.entities.Topic;
import org.wolvitor.ConsentSheet.repos.ConsentItemRepository;
import org.wolvitor.ConsentSheet.repos.ConsentSelectionRepository;
import org.wolvitor.ConsentSheet.repos.TopicRepository;
import org.wolvitor.enums.ConsentColor;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConsentItemProvisionerTest {

    @Mock
    private TopicRepository topicRepository;

    @Mock
    private ConsentItemRepository consentItemRepository;

    @Mock
    private ConsentSelectionRepository consentSelectionRepository;

    private ConsentItemProvisioner provisioner() {
        return new ConsentItemProvisioner(topicRepository, consentItemRepository, consentSelectionRepository);
    }

    private Topic topic(long id, String name, int ordering) {
        return new Topic(id, name, "desc for " + name, ordering, true);
    }

    @Test
    void copiesEveryActiveGlobalTopicPreservingNameDescriptionAndOrder() {
        when(topicRepository.findByActiveTrueOrderByOrderingAsc())
                .thenReturn(List.of(topic(1L, "Blood", 1), topic(2L, "Spiders", 2)));
        when(consentSelectionRepository.findByCampaignId(7L)).thenReturn(List.of());

        provisioner().provision(7L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ConsentItem>> saved = ArgumentCaptor.forClass(List.class);
        verify(consentItemRepository).saveAll(saved.capture());
        assertThat(saved.getValue())
                .extracting(ConsentItem::getCampaignId, ConsentItem::getName,
                        ConsentItem::getDescription, ConsentItem::getOrdering, ConsentItem::getSourceTopicId)
                .containsExactly(
                        Tuple.tuple(7L, "Blood", "desc for Blood", 1, 1L),
                        Tuple.tuple(7L, "Spiders", "desc for Spiders", 2, 2L));
    }

    @Test
    void rePointsExistingSelectionsFromTopicToTheNewItem() {
        Topic blood = topic(1L, "Blood", 1);
        when(topicRepository.findByActiveTrueOrderByOrderingAsc()).thenReturn(List.of(blood));
        ConsentItem persisted = new ConsentItem(99L, 7L, "Blood", "desc for Blood", 1, 1L);
        when(consentItemRepository.saveAll(anyList())).thenReturn(List.of(persisted));
        ConsentSelection selection =
                new ConsentSelection(50L, 7L, 5L, blood, null, ConsentColor.RED, Instant.now());
        when(consentSelectionRepository.findByCampaignId(7L)).thenReturn(List.of(selection));

        provisioner().provision(7L);

        assertThat(selection.getItem()).isSameAs(persisted);
        assertThat(selection.getColor()).isEqualTo(ConsentColor.RED);
        verify(consentSelectionRepository).saveAll(anyList());
    }

    @Test
    void leavesASelectionAloneWhenItsTopicIsNoLongerActive() {
        Topic blood = topic(1L, "Blood", 1);
        Topic retired = topic(2L, "Retired", 2);
        when(topicRepository.findByActiveTrueOrderByOrderingAsc()).thenReturn(List.of(blood));
        when(consentItemRepository.saveAll(anyList()))
                .thenReturn(List.of(new ConsentItem(99L, 7L, "Blood", "desc for Blood", 1, 1L)));
        ConsentSelection orphan =
                new ConsentSelection(50L, 7L, 5L, retired, null, ConsentColor.RED, Instant.now());
        when(consentSelectionRepository.findByCampaignId(7L)).thenReturn(List.of(orphan));

        provisioner().provision(7L);

        assertThat(orphan.getItem()).isNull();
    }

    @Test
    void doesNotTouchSelectionsThatAreAlreadyOnAnItem() {
        when(topicRepository.findByActiveTrueOrderByOrderingAsc()).thenReturn(List.of(topic(1L, "Blood", 1)));
        when(consentItemRepository.saveAll(anyList()))
                .thenReturn(List.of(new ConsentItem(99L, 7L, "Blood", "desc for Blood", 1, 1L)));
        ConsentItem existing = new ConsentItem(42L, 7L, "Clowns", null, 5, null);
        ConsentSelection already =
                new ConsentSelection(50L, 7L, 5L, null, existing, ConsentColor.GREEN, Instant.now());
        when(consentSelectionRepository.findByCampaignId(7L)).thenReturn(List.of(already));

        provisioner().provision(7L);

        assertThat(already.getItem()).isSameAs(existing);
    }

    @Test
    void savesNothingWhenThereAreNoActiveTopics() {
        when(topicRepository.findByActiveTrueOrderByOrderingAsc()).thenReturn(List.of());

        provisioner().provision(7L);

        verify(consentItemRepository, never()).saveAll(anyList());
    }
}
