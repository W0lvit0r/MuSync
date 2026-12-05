package org.wolvitor.Presence.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.Presence.OnlinePlayerDTO;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayerBoardServiceTest {

    @Mock
    private PresenceService presenceService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CampaignRepository campaignRepository;

    @InjectMocks
    private PlayerBoardService playerBoardService;

    private Campaign campaignWithOwner(long ownerId) {
        User owner = new User(ownerId, "DM", "dm@example.invalid", null, null, true, null, null);
        return new Campaign(1L, "Test Campaign", "code", Collections.singletonList(owner), owner, Collections.emptyList(), null);
    }

    @Test
    void noOnlineUsersReturnsEmptyBoard() {
        when(presenceService.onlineUserIds(1L)).thenReturn(List.of());

        List<OnlinePlayerDTO> board = playerBoardService.getOnlinePlayers(1L);

        assertThat(board).isEmpty();
    }

    @Test
    void resolvesEachOnlineUserIdToNameAndDmFlag() {
        when(presenceService.onlineUserIds(1L)).thenReturn(List.of(99L, 5L));
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(userRepository.findById(99L)).thenReturn(Optional.of(new User(99L, "DM", "dm@example.invalid", null, null, true, null, null)));
        when(userRepository.findById(5L)).thenReturn(Optional.of(new User(5L, "Player One", "p1@example.invalid", null, null, true, null, null)));

        List<OnlinePlayerDTO> board = playerBoardService.getOnlinePlayers(1L);

        assertThat(board).hasSize(2);
        OnlinePlayerDTO dm = board.stream().filter(p -> p.getUserId().equals(99L)).findFirst().orElseThrow();
        assertThat(dm.getName()).isEqualTo("DM");
        assertThat(dm.isDungeonMaster()).isTrue();
        OnlinePlayerDTO player = board.stream().filter(p -> p.getUserId().equals(5L)).findFirst().orElseThrow();
        assertThat(player.getName()).isEqualTo("Player One");
        assertThat(player.isDungeonMaster()).isFalse();
    }

    @Test
    void skipsOnlineUserIdsThatNoLongerResolveToAUser() {
        when(presenceService.onlineUserIds(1L)).thenReturn(List.of(5L));
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(userRepository.findById(5L)).thenReturn(Optional.empty());

        List<OnlinePlayerDTO> board = playerBoardService.getOnlinePlayers(1L);

        assertThat(board).isEmpty();
    }

    @Test
    void unknownCampaignStillReturnsUsersButNoneAreFlaggedAsDm() {
        when(presenceService.onlineUserIds(1L)).thenReturn(List.of(5L));
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());
        when(userRepository.findById(5L)).thenReturn(Optional.of(new User(5L, "Player One", "p1@example.invalid", null, null, true, null, null)));

        List<OnlinePlayerDTO> board = playerBoardService.getOnlinePlayers(1L);

        assertThat(board).hasSize(1);
        assertThat(board.get(0).isDungeonMaster()).isFalse();
    }
}
