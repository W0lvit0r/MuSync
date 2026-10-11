package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

// A class inside a class (subclasses spec). Global when campaignId is null
// (seeded, read-only), homebrew otherwise. A homebrew subclass belongs to
// one of its campaign's own classes or to any global class (D8).
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "subclasses")
public class Subclass implements Serializable, FeatureRoot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "class_id", nullable = false)
    private CharacterClass parentClass;

    private Long campaignId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "source_key", length = 64)
    private String sourceKey;

    @OneToMany(mappedBy = "subclass", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    private List<Feature> features = new ArrayList<>();

    // Seeding spec D5: a subclass that grants spellcasting (Eldritch Knight,
    // Arcane Trickster = THIRD). Null = the class's own progression applies.
    @Enumerated(EnumType.STRING)
    @Column(name = "caster_progression", length = 16)
    private CasterProgression casterProgression;

    // A12: EK/AT cast with INT although Fighter/Rogue don't cast. Null = the
    // parent class's ability applies.
    @Enumerated(EnumType.STRING)
    @Column(name = "spellcasting_ability", length = 16)
    private Ability spellcastingAbility;

    // P1: the class whose spell list a casting subclass uses (Eldritch
    // Knight -> Wizard). Null = the parent class's list applies.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "spell_list_class_id")
    private CharacterClass spellListClass;

    public Subclass(Long id, CharacterClass parentClass, Long campaignId, String name) {
        this.id = id;
        this.parentClass = parentClass;
        this.campaignId = campaignId;
        this.name = name;
    }

    public boolean isGlobal() {
        return campaignId == null;
    }

    @Override
    public void adopt(Feature feature) {
        feature.setSubclass(this);
    }
}
