package org.wolvitor.PotionCraft.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.wolvitor.PotionCraft.entities.BrewSession;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class BrewSessionRepositoryTest {

    @Autowired
    private BrewSessionRepository brewSessionRepository;

    @Test
    void savesAndFindsSessionWithAllFields() {
        BrewSession session = new BrewSession(null, 1L, 2L, 3L, 0, 0);

        BrewSession saved = brewSessionRepository.save(session);
        Optional<BrewSession> found = brewSessionRepository.findById(saved.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getCampaignId()).isEqualTo(1L);
        assertThat(found.get().getUserId()).isEqualTo(2L);
        assertThat(found.get().getRecipeId()).isEqualTo(3L);
        assertThat(found.get().getInvestedHours()).isEqualTo(0);
        assertThat(found.get().getBrewingProgress()).isEqualTo(0);
    }

    @Test
    void findByIdAndCampaignIdAndUserIdRejectsMismatchedCampaignOrUser() {
        BrewSession saved = brewSessionRepository.save(new BrewSession(null, 1L, 2L, 3L, 0, 0));

        assertThat(brewSessionRepository.findByIdAndCampaignIdAndUserId(saved.getId(), 1L, 2L)).isPresent();
        assertThat(brewSessionRepository.findByIdAndCampaignIdAndUserId(saved.getId(), 999L, 2L)).isEmpty();
        assertThat(brewSessionRepository.findByIdAndCampaignIdAndUserId(saved.getId(), 1L, 999L)).isEmpty();
    }

    @Test
    void findByCampaignIdAndUserIdAndRecipeIdReturnsMatch() {
        brewSessionRepository.save(new BrewSession(null, 1L, 2L, 3L, 1, 5));

        Optional<BrewSession> found = brewSessionRepository.findByCampaignIdAndUserIdAndRecipeId(1L, 2L, 3L);

        assertThat(found).isPresent();
        assertThat(found.get().getInvestedHours()).isEqualTo(1);
    }

    @Test
    void rejectsDuplicateCampaignUserRecipeTriple() {
        brewSessionRepository.saveAndFlush(new BrewSession(null, 1L, 2L, 3L, 0, 0));

        BrewSession duplicate = new BrewSession(null, 1L, 2L, 3L, 0, 0);

        assertThatThrownBy(() -> brewSessionRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
