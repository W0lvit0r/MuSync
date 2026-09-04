package org.wolvitor.PotionCraft.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.PotionCraft.entities.TeamUpParticipant;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class TeamUpParticipantRepositoryTest {

    @Autowired
    private TeamUpParticipantRepository teamUpParticipantRepository;

    @Test
    void findsAllParticipantsOfASession() {
        teamUpParticipantRepository.save(new TeamUpParticipant(null, 100L, 1L, 5L, null));
        teamUpParticipantRepository.save(new TeamUpParticipant(null, 100L, 1L, 6L, null));
        teamUpParticipantRepository.save(new TeamUpParticipant(null, 200L, 1L, 7L, null));

        List<TeamUpParticipant> found = teamUpParticipantRepository.findByTeamUpSessionId(100L);

        assertThat(found).hasSize(2);
    }

    @Test
    void findsAnExistingParticipationForAUserInACampaign() {
        teamUpParticipantRepository.save(new TeamUpParticipant(null, 100L, 1L, 5L, null));

        Optional<TeamUpParticipant> found = teamUpParticipantRepository.findByCampaignIdAndUserId(1L, 5L);
        Optional<TeamUpParticipant> notFound = teamUpParticipantRepository.findByCampaignIdAndUserId(1L, 6L);

        assertThat(found).isPresent();
        assertThat(notFound).isEmpty();
    }
}
