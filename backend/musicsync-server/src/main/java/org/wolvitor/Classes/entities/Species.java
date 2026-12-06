package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CreatureType;
import org.wolvitor.enums.SizeEnum;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// A species (species spec). Global when campaignId is null (seeded later,
// read-only), homebrew otherwise. Two levels at most (D2): a species with
// subspecies is a parent and owns no features; every other species is a
// leaf (D3). Only a leaf's sizes/creature type/abilities are ever read (D6).
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "species")
public class Species implements Serializable, FeatureRoot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long campaignId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Species parent;

    // Every campaign's subspecies of this species: a global parent can carry
    // homebrew subspecies of several campaigns. Readers filter by campaign.
    @OneToMany(mappedBy = "parent")
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("id ASC")
    private List<Species> subspecies = new ArrayList<>();

    @Column(nullable = false, length = 120)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "creature_type", length = 32)
    private CreatureType creatureType;

    @ElementCollection
    @CollectionTable(name = "species_sizes", joinColumns = @JoinColumn(name = "species_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "size", length = 32)
    @Fetch(FetchMode.SUBSELECT)
    private Set<SizeEnum> sizes = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "species_spellcasting_abilities", joinColumns = @JoinColumn(name = "species_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "ability", length = 32)
    @Fetch(FetchMode.SUBSELECT)
    private Set<Ability> spellcastingAbilities = new HashSet<>();

    // Stable seed identity of a global species; null on homebrew.
    @Column(name = "source_key", length = 64)
    private String sourceKey;

    @OneToMany(mappedBy = "species", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    private List<Feature> features = new ArrayList<>();

    public Species(Long id, Long campaignId, Species parent, String name) {
        this.id = id;
        this.campaignId = campaignId;
        this.parent = parent;
        this.name = name;
    }

    public boolean isGlobal() {
        return campaignId == null;
    }

    @Override
    public void adopt(Feature feature) {
        feature.setSpecies(this);
    }
}
