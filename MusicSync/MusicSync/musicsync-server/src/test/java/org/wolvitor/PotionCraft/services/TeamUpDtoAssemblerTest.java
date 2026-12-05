package org.wolvitor.PotionCraft.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.wolvitor.PotionCraft.entities.TeamUpParticipant;
import org.wolvitor.PotionCraft.entities.TeamUpSession;
import org.wolvitor.PotionCraft.repos.TeamUpParticipantRepository;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.PotionCraft.TeamUpSessionDTO;
import org.wolvitor.enums.TeamUpMode;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeamUpDtoAssemblerTest {

    @Mock
    private TeamUpParticipantRepository teamUpParticipantRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TeamUpDtoAssembler assembler;

    @Test
    void mapsASessionAndItsParticipantsAsActive() {
        TeamUpSession session = new TeamUpSession(100L, 1L, 10L, TeamUpMode.BREWING, 1, 5);
        TeamUpParticipant p1 = new TeamUpParticipant(1L, 100L, 1L, 5L, 4);
        TeamUpParticipant p2 = new TeamUpParticipant(2L, 100L, 1L, 6L, null);
        when(teamUpParticipantRepository.findByTeamUpSessionId(100L)).thenReturn(List.of(p1, p2));
        when(userRepository.findById(5L)).thenReturn(Optional.of(new User(5L, "Player One", "p1@example.invalid", null, null, true, null, null)));
        when(userRepository.findById(6L)).thenReturn(Optional.of(new User(6L, "Player Two", "p2@example.invalid", null, null, true, null, null)));

        TeamUpSessionDTO dto = assembler.toDto(session);

        assertThat(dto.getId()).isEqualTo(100L);
        assertThat(dto.getMode()).isEqualTo(TeamUpMode.BREWING);
        assertThat(dto.isActive()).isTrue();
        assertThat(dto.getParticipants()).hasSize(2);
        assertThat(dto.getParticipants().get(0).getName()).isEqualTo("Player One");
        assertThat(dto.getParticipants().get(0).getLastRoll()).isEqualTo(4);
        assertThat(dto.getParticipants().get(1).getLastRoll()).isNull();
    }

    @Test
    void fallsBackToUnknownNameWhenParticipantNoLongerExists() {
        TeamUpSession session = new TeamUpSession(100L, 1L, 10L, TeamUpMode.LEARNING, 0, null);
        TeamUpParticipant p1 = new TeamUpParticipant(1L, 100L, 1L, 5L, null);
        when(teamUpParticipantRepository.findByTeamUpSessionId(100L)).thenReturn(List.of(p1));
        when(userRepository.findById(5L)).thenReturn(Optional.empty());

        TeamUpSessionDTO dto = assembler.toDto(session);

        assertThat(dto.getParticipants().get(0).getName()).isEqualTo("Unknown");
    }
}
