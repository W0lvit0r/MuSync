package org.wolvitor.Inventory.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.common.entitites.CatalogItem;

// One inventory entry (MUSYNC-193). A character's entry has characterId set
// (userId = the character's owner); a Party Inventory entry has
// userId = PARTY_USER_ID and no character. Stackable items have one entry
// per (character, item) with a quantity; attunable items have one entry per
// copy (quantity 1). Uniqueness is enforced by the service and, in
// PostgreSQL, by partial unique indexes (V11) -- a plain unique constraint
// can't express "only for stackable rows" and treats NULL characterIds as
// distinct.
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "inventory_items")
public class InventoryItem {

    // Never a real user id (Postgres IDENTITY columns start at 1), so it's
    // a safe sentinel for "this row belongs to the Party Inventory."
    public static final Long PARTY_USER_ID = 0L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long campaignId;

    private Long userId;

    // Null for Party Inventory entries (and for rows of users who had no
    // character when V12 migrated the old user-based rows).
    @Column(name = "character_id")
    private Long characterId;

    @ManyToOne
    @JoinColumn(name = "catalog_item_id")
    private CatalogItem catalogItem;

    private Integer quantity;

    // Only character entries of attunable items can be attuned.
    private boolean attuned;

    // = !catalogItem.isAttunable() when the entry was created. Can't go stale:
    // an item's attunability can't change while any inventory holds it.
    private boolean stackable = true;

    // Part C2: granted by the character's background. Such a row never takes
    // part in stacking (V44 keeps it out of the one-stack index), so its
    // quantity is exactly what is left and a switch removes only it.
    @Column(name = "from_background", nullable = false)
    private boolean fromBackground;

    // Hand-written instead of @AllArgsConstructor: keeps the 5-arg shape
    // existing callers use. Character entries set characterId via its setter.
    public InventoryItem(Long id, Long campaignId, Long userId, CatalogItem catalogItem, Integer quantity) {
        this.id = id;
        this.campaignId = campaignId;
        this.userId = userId;
        this.catalogItem = catalogItem;
        this.quantity = quantity;
    }

    // A new entry in a character's inventory. Attunable items never stack.
    public static InventoryItem forCharacter(Long campaignId, Long ownerId, Long characterId,
                                             CatalogItem catalogItem, int quantity) {
        InventoryItem entry = new InventoryItem(null, campaignId, ownerId, catalogItem, quantity);
        entry.setCharacterId(characterId);
        entry.setStackable(!catalogItem.isAttunable());
        return entry;
    }
}
