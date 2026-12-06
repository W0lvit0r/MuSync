package org.wolvitor.PotionCraft.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.wolvitor.PotionCraft.entities.TeamUpParticipant;
import org.wolvitor.PotionCraft.entities.TeamUpSession;
import org.wolvitor.PotionCraft.repos.TeamUpParticipantRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.PotionCraft.TeamUpParticipantDTO;
import org.wolvitor.dtos.PotionCraft.TeamUpSessionDTO;

@Component
@RequiredArgsConstructor
public class TeamUpDtoAssembler {

    private final TeamUpParticipantRepository teamUpParticipantRepository;
    private final UserRepository userRepository;

    public TeamUpSessionDTO toDto(TeamUpSession session) {
        var participants = teamUpParticipantRepository.findByTeamUpSessionId(session.getId())
                .stream()
                .map(this::toDto)
                .toList();

        return new TeamUpSessionDTO(
                session.getId(),
                session.getCampaignId(),
                session.getRecipeId(),
                session.getMode(),
                session.getInvestedHours(),
                session.getBrewingProgress(),
                participants,
                true);
    }

    private TeamUpParticipantDTO toDto(TeamUpParticipant participant) {
        String name = userRepository.findById(participant.getUserId())
                .map(user -> user.getName())
                .orElse("Unknown");
        return new TeamUpParticipantDTO(participant.getUserId(), name, participant.getLastRoll());
    }
}
