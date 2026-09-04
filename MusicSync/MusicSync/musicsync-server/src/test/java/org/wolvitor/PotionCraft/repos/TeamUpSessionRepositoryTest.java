package org.wolvitor.PotionCraft.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.PotionCraft.entities.TeamUpSession;
import org.wolvitor.enums.TeamUpMode;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class TeamUpSessionRepositoryTest {

    @Autowired
    private TeamUpSessionRepository teamUpSessionRepository;

    @Test
    void findsByIdScopedToCampaign() {
        TeamUpSession saved = teamUpSessionRepository.save(new TeamUpSession(null, 1L, 10L, TeamUpMode.LEARNING, 0, null));

        Optional<TeamUpSession> found = teamUpSessionRepository.findByIdAndCampaignId(saved.getId(), 1L);
        Optional<TeamUpSession> wrongCampaign = teamUpSessionRepository.findByIdAndCampaignId(saved.getId(), 99L);

        assertThat(found).isPresent();
        assertThat(found.get().getMode()).isEqualTo(TeamUpMode.LEARNING);
        assertThat(wrongCampaign).isEmpty();
    }
}
