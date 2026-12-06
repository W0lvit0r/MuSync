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

// A feat (feats spec). Global when campaignId is null (seeded later,
// read-only), homebrew otherwise (D2). Its parts are features with feat_id
// set (D4), all granted when the feat is taken (D5). @BatchSize: a
// character's CharacterFeat rows point here LAZily, and the payload reads
// several of them at once.
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "feats")
@BatchSize(size = 32)
public class Feat implements Serializable, FeatureRoot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long campaignId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private boolean repeatable;

    // Stable seed identity of a global feat; null on homebrew (V31 CHECK).
    @Column(name = "source_key", length = 64)
    private String sourceKey;

    @OneToMany(mappedBy = "feat", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("position ASC")
    private List<FeatPrerequisite> prerequisites = new ArrayList<>();

    // Top-level parts in tree order (D14 walks them top-down).
    @OneToMany(mappedBy = "feat", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("id ASC")
    private List<Feature> features = new ArrayList<>();

    public Feat(Long id, Long campaignId, String name) {
        this.id = id;
        this.campaignId = campaignId;
        this.name = name;
    }

    public boolean isGlobal() {
        return campaignId == null;
    }

    @Override
    public void adopt(Feature feature) {
        feature.setFeat(this);
    }
}
