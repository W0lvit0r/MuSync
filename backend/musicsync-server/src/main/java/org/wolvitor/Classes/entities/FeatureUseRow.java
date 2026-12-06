package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// One level's worth of change to a Feature's max uses (seeding spec D3).
// Rows CARRY FORWARD like SpellUpcastRow; null maxUses means UNLIMITED
// (Archdruid), never zero.
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "feature_use_rows",
        uniqueConstraints = @UniqueConstraint(columnNames = {"feature_id", "level"}))
public class FeatureUseRow {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "feature_id")
    private Feature feature;

    @Column(name = "level", nullable = false)
    private int level;

    @Column(name = "max_uses")
    private Integer maxUses;
}
