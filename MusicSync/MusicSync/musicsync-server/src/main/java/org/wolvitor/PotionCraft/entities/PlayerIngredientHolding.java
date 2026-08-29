package org.wolvitor.PotionCraft.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.common.entitites.CatalogItem;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(
        name = "player_ingredient_holdings",
        uniqueConstraints = @UniqueConstraint(columnNames = {"campaign_id", "user_id", "catalog_item_id"})
)
public class PlayerIngredientHolding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long campaignId;

    private Long userId;

    @ManyToOne
    @JoinColumn(name = "catalog_item_id")
    private CatalogItem catalogItem;

    private Integer quantity;
}
