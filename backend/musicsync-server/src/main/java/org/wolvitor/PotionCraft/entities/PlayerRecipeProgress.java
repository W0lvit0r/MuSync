package org.wolvitor.PotionCraft.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(
        name = "player_recipe_progress",
        uniqueConstraints = @UniqueConstraint(columnNames = {"campaign_id", "user_id", "recipe_id"})
)
public class PlayerRecipeProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long campaignId;

    private Long userId;

    private Long recipeId;

    private Integer learnedAmount;

    private Boolean learned;
}
