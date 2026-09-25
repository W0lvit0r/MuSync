package org.wolvitor.Classes.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SpellAccessType;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "spell_effects")
public class SpellEffect extends Effect {

    @ManyToOne
    @JoinColumn(name = "spell_id")
    private Spell spell;

    @Enumerated(EnumType.STRING)
    private SpellAccessType accessType;

    // Both set iff accessType == LIMITED, both null iff PERMANENT --
    // enforced by ClassManagementService.
    private Integer maxUses;

    @Enumerated(EnumType.STRING)
    private RegainAt regainAt;

    // Seeding spec D3: how many of the owning feature's uses one use of this
    // action spends (SpellEffect: only meaningful for LIMITED). A pool is a
    // feature whose actions cost more than 1 (Flurry of Blows = 1 Ki,
    // Quickened Spell = 2 Sorcery Points).
    @Column(name = "use_cost", nullable = false)
    private int useCost = 1;
}
