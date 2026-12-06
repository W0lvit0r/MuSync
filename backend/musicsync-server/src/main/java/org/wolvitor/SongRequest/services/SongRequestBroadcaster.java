package org.wolvitor.SongRequest.services;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.wolvitor.SongRequest.repos.SongRequestRepository;
import org.wolvitor.dtos.SongRequest.SongRequestListDTO;

@Component
@RequiredArgsConstructor
public class SongRequestBroadcaster {

    private final SongRequestRepository songRequestRepository;
    private final SongRequestDtoAssembler songRequestDtoAssembler;
    private final SimpMessagingTemplate messagingTemplate;

    public void broadcast(Long campaignId) {
        var requests = songRequestRepository.findByCampaignIdOrderByRequestedAtAsc(campaignId)
                .stream()
                .map(songRequestDtoAssembler::toDto)
                .toList();
        messagingTemplate.convertAndSend(
                "/topic/campaign/" + campaignId + "/song-requests",
                new SongRequestListDTO(requests));
    }
}
