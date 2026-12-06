package org.wolvitor.PotionCraft.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.PotionCraft.entities.BrewSession;

import java.util.Optional;

@Repository
public interface BrewSessionRepository extends JpaRepository<BrewSession, Long> {
    Optional<BrewSession> findByIdAndCampaignIdAndUserId(Long id, Long campaignId, Long userId);
    Optional<BrewSession> findByCampaignIdAndUserIdAndRecipeId(Long campaignId, Long userId, Long recipeId);
}
