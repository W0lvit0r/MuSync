package org.wolvitor.Presence.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.wolvitor.dtos.Presence.OnlinePlayerDTO;
import org.wolvitor.dtos.Presence.PlayerBoardUpdateDTO;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayerBoardBroadcasterTest {

    @Mock
    private PlayerBoardService playerBoardService;

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private PlayerBoardBroadcaster playerBoardBroadcaster;

    @Test
    void broadcastsCurrentBoardToTheCampaignPlayersTopic() {
        List<OnlinePlayerDTO> board = List.of(new OnlinePlayerDTO(5L, "Player One", false));
        when(playerBoardService.getOnlinePlayers(1L)).thenReturn(board);

        playerBoardBroadcaster.broadcast(1L);

        ArgumentCaptor<PlayerBoardUpdateDTO> payloadCaptor = ArgumentCaptor.forClass(PlayerBoardUpdateDTO.class);
        verify(messagingTemplate).convertAndSend(org.mockito.ArgumentMatchers.eq("/topic/campaign/1/players"), payloadCaptor.capture());
        assertThat(payloadCaptor.getValue().getPlayers()).isEqualTo(board);
    }
}
