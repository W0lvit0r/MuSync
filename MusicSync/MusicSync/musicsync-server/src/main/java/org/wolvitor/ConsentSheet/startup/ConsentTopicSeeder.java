package org.wolvitor.ConsentSheet.startup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.wolvitor.ConsentSheet.entities.Topic;
import org.wolvitor.ConsentSheet.repos.TopicRepository;

import java.util.List;

// Unlike the feature dev seeders (@Profile("seed")), this is real application
// data every environment needs to use the feature at all - so it runs
// unconditionally at boot, same as MusicSyncStartup. Idempotent: only inserts
// when the table is empty, so it never overwrites topics a DM has edited or
// re-adds ones that were deliberately deactivated. Adding a new topic later
// is a data change (a new row/migration seeding it), never a code change here.
@Component
@RequiredArgsConstructor
@Slf4j
public class ConsentTopicSeeder {

    private final TopicRepository topicRepository;

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        if (topicRepository.count() > 0) {
            return;
        }

        List<Topic> defaults = List.of(
                new Topic(null, "Violence & Gore", "Graphic depictions of violence or bodily harm.", 1, true),
                new Topic(null, "Character Death", "Player or major NPC characters dying.", 2, true),
                new Topic(null, "Sexual Content", "Romantic or sexual themes and content.", 3, true),
                new Topic(null, "Torture", "Depictions of torture or extreme cruelty.", 4, true),
                new Topic(null, "Phobias (Spiders/Insects)", "Large or numerous spiders/insects.", 5, true),
                new Topic(null, "Confinement", "Being trapped, buried alive, or similarly confined.", 6, true),
                new Topic(null, "Substance Abuse", "Depictions of addiction or substance abuse.", 7, true),
                new Topic(null, "Discrimination", "In-fiction sexism, racism, or other bigotry.", 8, true)
        );
        topicRepository.saveAll(defaults);
        log.info("Consent-Sheet topic seed inserted: {} default topics.", defaults.size());
    }
}
