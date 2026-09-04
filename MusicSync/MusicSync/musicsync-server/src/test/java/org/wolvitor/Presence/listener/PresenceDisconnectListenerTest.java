package org.wolvitor.Presence.listener;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.wolvitor.Presence.services.PlayerBoardBroadcaster;
import org.wolvitor.Presence.services.PresenceService;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PresenceDisconnectListenerTest {

    @Mock
    private PresenceService presenceService;

    @Mock
    private PlayerBoardBroadcaster playerBoardBroadcaster;

    @InjectMocks
    private PresenceDisconnectListener listener;

    private SessionDisconnectEvent disconnectEventFor(String sessionId) {
        Message<byte[]> message = MessageBuilder.withPayload(new byte[0]).build();
        return new SessionDisconnectEvent(this, message, sessionId, CloseStatus.NORMAL);
    }

    @Test
    void removesPresenceAndBroadcastsTheCampaignItLeft() {
        when(presenceService.leave("session-1")).thenReturn(1L);

        listener.onSessionDisconnect(disconnectEventFor("session-1"));

        verify(playerBoardBroadcaster).broadcast(1L);
    }

    @Test
    void disconnectOfAnUntrackedSessionDoesNotBroadcast() {
        when(presenceService.leave("session-1")).thenReturn(null);

        listener.onSessionDisconnect(disconnectEventFor("session-1"));

        verify(playerBoardBroadcaster, never()).broadcast(org.mockito.ArgumentMatchers.any());
    }
}
