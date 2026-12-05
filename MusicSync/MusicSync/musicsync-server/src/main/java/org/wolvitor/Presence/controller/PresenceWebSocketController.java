package org.wolvitor.Presence.controller;

import org.springframework.messaging.MessageDeliveryException;
import org.wolvitor.common.auth.UserPrincipal;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.stereotype.Controller;
import org.wolvitor.Presence.services.PlayerBoardBroadcaster;
import org.wolvitor.Presence.services.PresenceService;
import org.wolvitor.dtos.Presence.PresenceJoinRequestDTO;

@Controller
@RequiredArgsConstructor
public class PresenceWebSocketController {

    private final PresenceService presenceService;
    private final PlayerBoardBroadcaster playerBoardBroadcaster;

    @MessageMapping("/campaign/{campaignId}/presence/join")
    public void join(@DestinationVariable("campaignId") Long campaignId,
                      @Payload PresenceJoinRequestDTO payload,
                      SimpMessageHeaderAccessor headerAccessor) {
        // The user comes from the authenticated session, not from the payload,
        // so nobody can mark someone else as online.
        Long userId = UserPrincipal.idOf(headerAccessor.getUser())
                .orElseThrow(() -> new MessageDeliveryException("Not authenticated."));
        presenceService.join(headerAccessor.getSessionId(), campaignId, userId);
        playerBoardBroadcaster.broadcast(campaignId);
    }

    @MessageMapping("/campaign/{campaignId}/presence/leave")
    public void leave(SimpMessageHeaderAccessor headerAccessor) {
        Long campaignId = presenceService.leave(headerAccessor.getSessionId());
        if (campaignId != null) {
            playerBoardBroadcaster.broadcast(campaignId);
        }
    }
}
