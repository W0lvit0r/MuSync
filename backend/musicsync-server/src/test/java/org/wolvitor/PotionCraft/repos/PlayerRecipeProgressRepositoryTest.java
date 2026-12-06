package org.wolvitor.PotionCraft.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.wolvitor.PotionCraft.entities.PlayerRecipeProgress;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class PlayerRecipeProgressRepositoryTest {

    @Autowired
    private PlayerRecipeProgressRepository playerRecipeProgressRepository;

    @Test
    void savesAndFindsProgressWithAllFields() {
        PlayerRecipeProgress progress = new PlayerRecipeProgress(null, 1L, 2L, 3L, 7, false);

        PlayerRecipeProgress saved = playerRecipeProgressRepository.save(progress);
        Optional<PlayerRecipeProgress> found = playerRecipeProgressRepository.findById(saved.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getCampaignId()).isEqualTo(1L);
        assertThat(found.get().getUserId()).isEqualTo(2L);
        assertThat(found.get().getRecipeId()).isEqualTo(3L);
        assertThat(found.get().getLearnedAmount()).isEqualTo(7);
        assertThat(found.get().getLearned()).isFalse();
    }

    @Test
    void findByCampaignIdAndUserIdReturnsOnlyMatchingRows() {
        playerRecipeProgressRepository.save(new PlayerRecipeProgress(null, 1L, 10L, 100L, 5, false));
        playerRecipeProgressRepository.save(new PlayerRecipeProgress(null, 1L, 10L, 101L, 12, true));
        playerRecipeProgressRepository.save(new PlayerRecipeProgress(null, 1L, 20L, 100L, 3, false));
        playerRecipeProgressRepository.save(new PlayerRecipeProgress(null, 2L, 10L, 100L, 9, false));

        List<PlayerRecipeProgress> result = playerRecipeProgressRepository.findByCampaignIdAndUserId(1L, 10L);

        assertThat(result).hasSize(2);
        assertThat(result).extracting(PlayerRecipeProgress::getRecipeId).containsExactlyInAnyOrder(100L, 101L);
    }

    @Test
    void findByCampaignIdAndUserIdAndRecipeIdReturnsSingleMatch() {
        playerRecipeProgressRepository.save(new PlayerRecipeProgress(null, 1L, 10L, 100L, 5, false));

        Optional<PlayerRecipeProgress> found = playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(1L, 10L, 100L);

        assertThat(found).isPresent();
        assertThat(found.get().getLearnedAmount()).isEqualTo(5);
    }

    @Test
    void rejectsDuplicateCampaignUserRecipeTriple() {
        playerRecipeProgressRepository.saveAndFlush(new PlayerRecipeProgress(null, 1L, 10L, 100L, 5, false));

        PlayerRecipeProgress duplicate = new PlayerRecipeProgress(null, 1L, 10L, 100L, 9, true);

        assertThatThrownBy(() -> playerRecipeProgressRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
