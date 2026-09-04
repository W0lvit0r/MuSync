package org.wolvitor.Presence.services;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.wolvitor.dtos.Presence.PlayerBoardUpdateDTO;

@Component
@RequiredArgsConstructor
public class PlayerBoardBroadcaster {

    private final PlayerBoardService playerBoardService;
    private final SimpMessagingTemplate messagingTemplate;

    public void broadcast(Long campaignId) {
        messagingTemplate.convertAndSend(
                "/topic/campaign/" + campaignId + "/players",
                new PlayerBoardUpdateDTO(playerBoardService.getOnlinePlayers(campaignId)));
    }
}
