package org.wolvitor.ConsentSheet.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.ConsentSheet.entities.Topic;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class TopicRepositoryTest {

    @Autowired
    private TopicRepository topicRepository;

    @Test
    void findsActiveTopicsOrderedByOrderingAscending() {
        topicRepository.save(new Topic(null, "Sexism", "desc", 2, true));
        topicRepository.save(new Topic(null, "Blood", "desc", 1, true));
        topicRepository.save(new Topic(null, "Retired Topic", "desc", 0, false));

        List<Topic> found = topicRepository.findByActiveTrueOrderByOrderingAsc();

        assertThat(found).hasSize(2);
        assertThat(found.get(0).getName()).isEqualTo("Blood");
        assertThat(found.get(1).getName()).isEqualTo("Sexism");
    }
}
