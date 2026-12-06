package org.wolvitor.ConsentSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.ConsentSheet.entities.ConsentItem;
import org.wolvitor.ConsentSheet.entities.ConsentSelection;
import org.wolvitor.ConsentSheet.entities.Topic;
import org.wolvitor.ConsentSheet.repos.ConsentItemRepository;
import org.wolvitor.ConsentSheet.repos.ConsentSelectionRepository;
import org.wolvitor.ConsentSheet.repos.TopicRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Copies the global topic template into one campaign, once. Assumes the
// caller has already established that the campaign has no items yet -
// ConsentItemService.ensureProvisioned does that check and owns the race
// handling, because a @Transactional method cannot usefully catch its own
// constraint violation (the transaction is already rollback-only by then).
@Service
@RequiredArgsConstructor
public class ConsentItemProvisioner {

    private final TopicRepository topicRepository;
    private final ConsentItemRepository consentItemRepository;
    private final ConsentSelectionRepository consentSelectionRepository;

    @Transactional
    public void provision(Long campaignId) {
        List<Topic> topics = topicRepository.findByActiveTrueOrderByOrderingAsc();
        if (topics.isEmpty()) {
            return;
        }

        List<ConsentItem> copies = topics.stream()
                .map(topic -> new ConsentItem(
                        null, campaignId, topic.getName(), topic.getDescription(),
                        topic.getOrdering(), topic.getId()))
                .toList();
        List<ConsentItem> saved = consentItemRepository.saveAll(copies);

        Map<Long, ConsentItem> itemBySourceTopicId = new HashMap<>();
        for (ConsentItem item : saved) {
            itemBySourceTopicId.put(item.getSourceTopicId(), item);
        }

        List<ConsentSelection> rePointed = new ArrayList<>();
        for (ConsentSelection selection : consentSelectionRepository.findByCampaignId(campaignId)) {
            // Already on an item, or pointing at a topic that has since been
            // deactivated and therefore has no copy: leave it exactly as it is.
            if (selection.getItem() != null || selection.getTopic() == null) {
                continue;
            }
            ConsentItem item = itemBySourceTopicId.get(selection.getTopic().getId());
            if (item == null) {
                continue;
            }
            selection.setItem(item);
            rePointed.add(selection);
        }
        if (!rePointed.isEmpty()) {
            consentSelectionRepository.saveAll(rePointed);
        }
    }
}
