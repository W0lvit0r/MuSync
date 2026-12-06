package org.wolvitor.PotionCraft.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.PotionCraft.entities.RecipeIngredient;

@Repository
public interface RecipeIngredientRepository extends JpaRepository<RecipeIngredient, Long> {
    boolean existsByCatalogItem_Id(Long catalogItemId);
}
