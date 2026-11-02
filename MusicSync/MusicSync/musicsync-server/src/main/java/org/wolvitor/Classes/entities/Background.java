package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

// A background (Part C1). Global when campaignId is null (seeded, read-only),
// homebrew otherwise. Its parts are flat features with background_id set,
// all granted when the background is taken; gold is gold pieces only (P1).
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "backgrounds")
@BatchSize(size = 32)
public class Background implements Serializable, FeatureRoot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long campaignId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    // Starting gold pieces.
    @Column(nullable = false)
    private int gold;

    // Stable seed identity of a global background; null on homebrew (V42 CHECK).
    @Column(name = "source_key", length = 64)
    private String sourceKey;

    @OneToMany(mappedBy = "background", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("id ASC")
    private List<Feature> features = new ArrayList<>();

    @OneToMany(mappedBy = "background", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("position ASC")
    private List<BackgroundEquipment> equipment = new ArrayList<>();

    public boolean isGlobal() {
        return campaignId == null;
    }

    @Override
    public void adopt(Feature feature) {
        feature.setBackground(this);
    }
}
