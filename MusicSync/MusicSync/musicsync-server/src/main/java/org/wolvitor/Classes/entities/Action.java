package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.TimeUnit;

import java.io.Serializable;
import java.util.List;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "actions")
public class Action implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "feature_id")
    private Feature feature;

    @Enumerated(EnumType.STRING)
    private ActionType actionType;

    // Named "attack", not "isAttack" -- see the plan's Global Constraints
    // (Lombok's is-prefix getter special-casing is a known Jackson footgun).
    // Lombok generates isAttack()/setAttack(boolean) from this field.
    private boolean attack;

    private String description;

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

    private Integer range;

    private Integer durationAmount;

    @Enumerated(EnumType.STRING)
    private TimeUnit durationUnit;

    @OneToMany(mappedBy = "action", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Damage> damages;
}
