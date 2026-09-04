package org.wolvitor.Presence.listener;

import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.wolvitor.Presence.services.PlayerBoardBroadcaster;
import org.wolvitor.Presence.services.PresenceService;

// Catches ungraceful disconnects (tab close, network loss, browser crash) that
// never send an explicit "presence/leave" message, so the player board can't
// get stuck showing someone who is no longer there.
@Component
@RequiredArgsConstructor
public class PresenceDisconnectListener {

    private final PresenceService presenceService;
    private final PlayerBoardBroadcaster playerBoardBroadcaster;

    @EventListener
    public void onSessionDisconnect(SessionDisconnectEvent event) {
        Long campaignId = presenceService.leave(event.getSessionId());
        if (campaignId != null) {
            playerBoardBroadcaster.broadcast(campaignId);
        }
    }
}
