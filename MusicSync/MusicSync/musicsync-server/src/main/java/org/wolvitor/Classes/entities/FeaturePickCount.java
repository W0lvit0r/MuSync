package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

// One row of a CHOICE feature's step table (D4): from `level` on, the
// player picks `picks` options, until the next row's level. The unique
// constraint mirrors V29's feature_pick_counts_feature_level_key.
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "feature_pick_counts",
        uniqueConstraints = @UniqueConstraint(name = "feature_pick_counts_feature_level_key",
                columnNames = {"feature_id", "level"}))
public class FeaturePickCount implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "feature_id", nullable = false)
    private Feature feature;

    @Column(nullable = false)
    private int level;

    @Column(nullable = false)
    private int picks;
}
