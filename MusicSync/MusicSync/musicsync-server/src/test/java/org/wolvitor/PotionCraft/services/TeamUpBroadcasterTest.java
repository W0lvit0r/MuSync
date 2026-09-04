package org.wolvitor.PotionCraft.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.wolvitor.dtos.PotionCraft.TeamUpSessionDTO;
import org.wolvitor.enums.TeamUpMode;

import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TeamUpBroadcasterTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private TeamUpBroadcaster teamUpBroadcaster;

    @Test
    void broadcastsTheGivenDtoToTheCampaignTeamUpTopic() {
        TeamUpSessionDTO dto = new TeamUpSessionDTO(100L, 1L, 10L, TeamUpMode.BREWING, 1, 5, List.of(), true);

        teamUpBroadcaster.broadcast(1L, dto);

        verify(messagingTemplate).convertAndSend(eq("/topic/campaign/1/teamup"), eq(dto));
    }
}
