package org.wolvitor.PotionCraft.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.PotionCraft.entities.Recipe;

import java.util.List;

@Repository
public interface RecipeRepository extends JpaRepository<Recipe, Long> {
    List<Recipe> findByCampaignId(Long campaignId);
    boolean existsByCampaignId(Long campaignId);
    boolean existsByItemResult_Id(Long catalogItemId);
}
