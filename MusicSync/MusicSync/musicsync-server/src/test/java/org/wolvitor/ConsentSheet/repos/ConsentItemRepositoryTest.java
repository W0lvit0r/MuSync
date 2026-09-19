package org.wolvitor.ConsentSheet.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.ConsentSheet.entities.ConsentItem;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class ConsentItemRepositoryTest {

    @Autowired
    private ConsentItemRepository consentItemRepository;

    private ConsentItem item(long campaignId, String name, int ordering) {
        return consentItemRepository.save(new ConsentItem(null, campaignId, name, "desc", ordering, null));
    }

    @Test
    void listsOnlyTheCampaignsOwnItemsInOrder() {
        item(1L, "Second", 2);
        item(1L, "First", 1);
        item(2L, "Other campaign", 1);

        List<ConsentItem> found = consentItemRepository.findByCampaignIdOrderByOrderingAsc(1L);

        assertThat(found).extracting(ConsentItem::getName).containsExactly("First", "Second");
    }

    @Test
    void existsByCampaignIdDistinguishesProvisionedFromUnprovisioned() {
        item(1L, "Blood", 1);

        assertThat(consentItemRepository.existsByCampaignId(1L)).isTrue();
        assertThat(consentItemRepository.existsByCampaignId(2L)).isFalse();
    }

    @Test
    void findByIdAndCampaignIdRefusesAnItemFromAnotherCampaign() {
        ConsentItem foreign = item(2L, "Blood", 1);

        assertThat(consentItemRepository.findByIdAndCampaignId(foreign.getId(), 1L)).isEmpty();
        assertThat(consentItemRepository.findByIdAndCampaignId(foreign.getId(), 2L)).isPresent();
    }

    @Test
    void findsTheHighestOrderingToAppendAfter() {
        item(1L, "First", 1);
        item(1L, "Third", 3);
        item(1L, "Second", 2);

        assertThat(consentItemRepository.findFirstByCampaignIdOrderByOrderingDesc(1L))
                .get()
                .extracting(ConsentItem::getOrdering)
                .isEqualTo(3);
    }

    @Test
    void findsADuplicateNameIgnoringCaseWithinTheCampaignOnly() {
        item(1L, "Blood", 1);

        assertThat(consentItemRepository.findByCampaignIdAndNameIgnoreCase(1L, "blood")).isPresent();
        assertThat(consentItemRepository.findByCampaignIdAndNameIgnoreCase(1L, "BLOOD")).isPresent();
        assertThat(consentItemRepository.findByCampaignIdAndNameIgnoreCase(2L, "Blood")).isEmpty();
    }
}
