package org.wolvitor.PotionCraft.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.PotionCraft.entities.PlayerRecipeProgress;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlayerRecipeProgressRepository extends JpaRepository<PlayerRecipeProgress, Long> {
    List<PlayerRecipeProgress> findByCampaignIdAndUserId(Long campaignId, Long userId);
    Optional<PlayerRecipeProgress> findByCampaignIdAndUserIdAndRecipeId(Long campaignId, Long userId, Long recipeId);
}
