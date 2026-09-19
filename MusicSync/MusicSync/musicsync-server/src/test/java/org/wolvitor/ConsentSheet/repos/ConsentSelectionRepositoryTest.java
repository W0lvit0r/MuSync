package org.wolvitor.ConsentSheet.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.ConsentSheet.entities.ConsentSelection;
import org.wolvitor.ConsentSheet.entities.Topic;
import org.wolvitor.enums.ConsentColor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class ConsentSelectionRepositoryTest {

    @Autowired
    private ConsentSelectionRepository consentSelectionRepository;

    @Autowired
    private TopicRepository topicRepository;

    private Topic topic(String name) {
        return topicRepository.save(new Topic(null, name, "desc", 1, true));
    }

    @Test
    void findsSelectionsForACampaignAndPlayer() {
        Topic blood = topic("Blood");
        Topic spiders = topic("Spiders");
        consentSelectionRepository.save(new ConsentSelection(null, 1L, 5L, blood, null, ConsentColor.YELLOW, Instant.now()));
        consentSelectionRepository.save(new ConsentSelection(null, 1L, 5L, spiders, null, ConsentColor.RED, Instant.now()));
        consentSelectionRepository.save(new ConsentSelection(null, 1L, 6L, blood, null, ConsentColor.GREEN, Instant.now()));
        consentSelectionRepository.save(new ConsentSelection(null, 2L, 5L, blood, null, ConsentColor.RED, Instant.now()));

        List<ConsentSelection> found = consentSelectionRepository.findByCampaignIdAndPlayerUserId(1L, 5L);

        assertThat(found).hasSize(2);
    }

    @Test
    void findsExistingSelectionByCampaignPlayerAndTopic() {
        Topic blood = topic("Blood");
        consentSelectionRepository.save(new ConsentSelection(null, 1L, 5L, blood, null, ConsentColor.YELLOW, Instant.now()));

        Optional<ConsentSelection> found =
                consentSelectionRepository.findByCampaignIdAndPlayerUserIdAndTopicId(1L, 5L, blood.getId());
        Optional<ConsentSelection> wrongCampaign =
                consentSelectionRepository.findByCampaignIdAndPlayerUserIdAndTopicId(99L, 5L, blood.getId());

        assertThat(found).isPresent();
        assertThat(wrongCampaign).isEmpty();
    }

    @Test
    void findsAllSelectionsForACampaignAcrossPlayers() {
        Topic blood = topic("Blood");
        consentSelectionRepository.save(new ConsentSelection(null, 1L, 5L, blood, null, ConsentColor.YELLOW, Instant.now()));
        consentSelectionRepository.save(new ConsentSelection(null, 1L, 6L, blood, null, ConsentColor.RED, Instant.now()));
        consentSelectionRepository.save(new ConsentSelection(null, 2L, 5L, blood, null, ConsentColor.RED, Instant.now()));

        List<ConsentSelection> found = consentSelectionRepository.findByCampaignId(1L);

        assertThat(found).hasSize(2);
    }
}
