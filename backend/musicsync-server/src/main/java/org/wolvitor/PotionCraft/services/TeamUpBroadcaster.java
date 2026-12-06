package org.wolvitor.PotionCraft.services;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.wolvitor.dtos.PotionCraft.TeamUpSessionDTO;

@Component
@RequiredArgsConstructor
public class TeamUpBroadcaster {

    private final SimpMessagingTemplate messagingTemplate;

    public void broadcast(Long campaignId, TeamUpSessionDTO dto) {
        messagingTemplate.convertAndSend("/topic/campaign/" + campaignId + "/teamup", dto);
    }
}
