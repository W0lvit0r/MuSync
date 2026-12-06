package org.wolvitor.Presence.controller;

import org.springframework.messaging.MessageDeliveryException;
import org.wolvitor.common.auth.UserPrincipal;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.wolvitor.Presence.services.PlayerBoardBroadcaster;
import org.wolvitor.Presence.services.PresenceService;
import org.wolvitor.dtos.Presence.PresenceJoinRequestDTO;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PresenceWebSocketControllerTest {

    @Mock
    private PresenceService presenceService;

    @Mock
    private PlayerBoardBroadcaster playerBoardBroadcaster;

    @InjectMocks
    private PresenceWebSocketController controller;

    private SimpMessageHeaderAccessor accessorFor(String sessionId) {
        SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create();
        accessor.setSessionId(sessionId);
        return accessor;
    }

    @Test
    void joinRegistersPresenceOfTheAuthenticatedUserAndBroadcastsTheBoard() {
        SimpMessageHeaderAccessor accessor = accessorFor("session-1");
        accessor.setUser(new UserPrincipal(5L));

        // The payload names someone else: the session's user wins.
        controller.join(1L, new PresenceJoinRequestDTO(99L), accessor);

        verify(presenceService).join("session-1", 1L, 5L);
        verify(playerBoardBroadcaster).broadcast(1L);
    }

    @Test
    void joinWithoutAnAuthenticatedUserIsRefused() {
        assertThatThrownBy(() -> controller.join(1L, new PresenceJoinRequestDTO(5L), accessorFor("session-1")))
                .isInstanceOf(MessageDeliveryException.class);

        verify(presenceService, never()).join(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void leaveBroadcastsTheBoardOfTheCampaignItLeft() {
        when(presenceService.leave("session-1")).thenReturn(1L);

        controller.leave(accessorFor("session-1"));

        verify(playerBoardBroadcaster).broadcast(1L);
    }

    @Test
    void leaveOfAnUntrackedSessionDoesNotBroadcast() {
        when(presenceService.leave("session-1")).thenReturn(null);

        controller.leave(accessorFor("session-1"));

        verify(playerBoardBroadcaster, never()).broadcast(org.mockito.ArgumentMatchers.any());
    }
}
