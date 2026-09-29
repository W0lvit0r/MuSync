package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.TimeUnit;

import java.io.Serializable;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "actions")
public class Action implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "feature_id")
    private Feature feature;

    // The other possible owner (MUSYNC-220): exactly one of feature and
    // catalogItem is set -- enforced by ClassManagementService and
    // ItemAbilityService, with a check constraint as a safety net.
    @ManyToOne
    @JoinColumn(name = "catalog_item_id")
    private CatalogItem catalogItem;

    // Item-owned Actions only: the Action exists for a character only while
    // the item's inventory entry is attuned.
    @Column(name = "requires_attunement")
    private boolean requiresAttunement;

    // Marks the Action generated for a WEAPON item (MUSYNC-230). It mirrors
    // the weapon's values and can't be edited or deleted on its own.
    @Column(name = "weapon_attack")
    private boolean weaponAttack;

    @Enumerated(EnumType.STRING)
    private ActionType actionType;

    // Named "attack", not "isAttack" -- see the plan's Global Constraints
    // (Lombok's is-prefix getter special-casing is a known Jackson footgun).
    // Lombok generates isAttack()/setAttack(boolean) from this field.
    private boolean attack;

    @Column(columnDefinition = "TEXT")
    private String description;

    // Short display label (BE-1). Distinct from description, which stays the
    // long-form text. The "Unnamed" default exists only so the hand-written
    // constructor below can keep the parameter list its ~100 existing callers
    // use -- it is safe in production only because every writer
    // (ClassManagementService, ItemAbilityService, WeaponAttackActionSync,
    // the SRD content seeders) sets a real name: validated on request paths,
    // synced from the item for the weapon attack, from the seed file in the
    // seeders. A new writer must do the same.
    @Column(nullable = false, length = 120)
    private String name = "Unnamed";

    // Max 1 level deep: a Sub-Action's own parentAction must itself have a
    // null parentAction. Enforced by ClassManagementService on write, not
    // by the schema (a self-referencing FK can't express "depth <= 1").
    @ManyToOne
    @JoinColumn(name = "parent_action_id")
    private Action parentAction;

    // The four fields below are only ever set when attack is true --
    // enforced by ClassManagementService, not the schema.
    @Enumerated(EnumType.STRING)
    private Ability mainAbility;

    // Stored only (MUSYNC-229); the ToHit calculation decides later how it
    // is applied. Attack-only, like the fields around it.
    @Column(name = "attack_modifier")
    private Integer attackModifier;

    private Integer range;

    private Integer durationAmount;

    @Enumerated(EnumType.STRING)
    private TimeUnit durationUnit;

    @OneToMany(mappedBy = "action", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    private List<Damage> damages;

    // Seeding spec D3: how many of the owning feature's uses one use of this
    // action spends (SpellEffect: only meaningful for LIMITED). A pool is a
    // feature whose actions cost more than 1 (Flurry of Blows = 1 Ki,
    // Quickened Spell = 2 Sorcery Points).
    @Column(name = "use_cost", nullable = false)
    private int useCost = 1;

    // Hand-written instead of @AllArgsConstructor: keeps the 11-arg shape
    // the class code and its tests use. Item-owned Actions set catalogItem
    // and requiresAttunement via setters.
    public Action(Long id, Feature feature, ActionType actionType, boolean attack, String description,
                  Action parentAction, Ability mainAbility, Integer range, Integer durationAmount,
                  TimeUnit durationUnit, List<Damage> damages) {
        this.id = id;
        this.feature = feature;
        this.actionType = actionType;
        this.attack = attack;
        this.description = description;
        this.parentAction = parentAction;
        this.mainAbility = mainAbility;
        this.range = range;
        this.durationAmount = durationAmount;
        this.durationUnit = durationUnit;
        this.damages = damages;
    }
}
