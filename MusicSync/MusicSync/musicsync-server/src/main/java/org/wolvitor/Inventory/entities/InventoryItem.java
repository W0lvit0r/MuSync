package org.wolvitor.Inventory.entities;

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
        name = "inventory_items",
        uniqueConstraints = @UniqueConstraint(columnNames = {"campaign_id", "user_id", "catalog_item_id"})
)
public class InventoryItem {

    // Never a real user id (Postgres IDENTITY columns start at 1), so it's
    // a safe sentinel for "this row belongs to the Party Inventory."
    // Deliberately a real, non-null value rather than a nullable userId:
    // Postgres treats NULL as distinct in unique constraints, which would
    // let duplicate party rows slip past @UniqueConstraint below. 0 doesn't
    // have that problem.
    public static final Long PARTY_USER_ID = 0L;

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
