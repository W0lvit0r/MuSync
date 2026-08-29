package org.wolvitor.MuSync.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.wolvitor.events.AmbienceEvent;
import org.wolvitor.events.MusicEvent;
import org.wolvitor.events.SoundboardEvent;

@Controller
public class MusicWebSocketController {

    private final SimpMessagingTemplate messagingTemplate;

    @Autowired
    public MusicWebSocketController(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    @MessageMapping("/campaign/{campaignId}/music")
    public void handleMusic(@DestinationVariable("campaignId") Long campaignId, @Payload MusicEvent event) {
        System.out.println("🎵 Received MUSIC event from campaign " + campaignId + ": " + event.getAction());
        // broadcast to all subscribers of /topic/campaign/{id};
        messagingTemplate.convertAndSend("/topic/campaign/" + campaignId + "/music", event);
    }

    @MessageMapping("/campaign/{campaignId}/ambience")
    public void handleAmbience(@DestinationVariable("campaignId") Long campaignId, @Payload AmbienceEvent event) {
        System.out.println("🎵 Received AMBIENCE event from campaign " + campaignId + ": " + event.getAction());
        // broadcast to all subscribers of /topic/campaign/{id}
        messagingTemplate.convertAndSend("/topic/campaign/" + campaignId + "/ambience", event);
    }

    @MessageMapping("/campaign/{campaignId}/soundboard")
    public void handleSoundboard(@DestinationVariable("campaignId") Long campaignId, @Payload SoundboardEvent event) {
        System.out.println("🎵 Received MUSIC event from campaign " + campaignId + ": " + event.getTrackName());
        // broadcast to all subscribers of /topic/campaign/{id}
        System.out.println("SEND: " + event.getTrackName());
        messagingTemplate.convertAndSend("/topic/campaign/" + campaignId + "/soundboard", event);
    }
}
