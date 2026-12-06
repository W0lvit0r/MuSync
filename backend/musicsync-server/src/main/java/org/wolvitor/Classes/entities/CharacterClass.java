package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.Die;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

// Named CharacterClass, not Class, to avoid shadowing java.lang.Class in
// any file that imports both -- purely an internal naming choice, invisible
// to the wire format (ClassDTO, /classes routes) and to the FE.
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "classes")
public class CharacterClass implements Serializable, FeatureRoot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long campaignId;

    private String name;

    // Loaded with one subselect for all loaded classes (BE-4, MUSYNC-231), so
    // reading a character's feature actions doesn't query per class entry --
    // same pattern as CatalogItem.actions/passives.
    @OneToMany(mappedBy = "characterClass", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    private List<Feature> features;

    @Enumerated(EnumType.STRING)
    private CasterProgression casterProgression;

    // Rules data. On a global class (campaignId == null) these come from the
    // SRD seed; on a homebrew class the DM edits them (class-model-merge).
    @Enumerated(EnumType.STRING)
    private Die hitDie;

    @ElementCollection
    @CollectionTable(name = "class_main_abilities", joinColumns = @JoinColumn(name = "class_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "ability")
    @OrderColumn(name = "ability_order")
    @Fetch(FetchMode.SUBSELECT)
    private List<Ability> mainAbilities = new ArrayList<>();

    // D8: saving-throw proficiencies this class grants as a first class.
    @ElementCollection
    @CollectionTable(name = "class_saving_throws", joinColumns = @JoinColumn(name = "class_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "ability")
    @OrderColumn(name = "ability_order")
    @Fetch(FetchMode.SUBSELECT)
    private List<Ability> savingThrowProficiencies = new ArrayList<>();

    // Null for a class that doesn't cast; a subclass may override it.
    @Enumerated(EnumType.STRING)
    @Column(name = "spellcasting_ability", length = 16)
    private Ability spellcastingAbility;

    // Stable seed identity of a global class ("cleric"); null on homebrew.
    // GlobalClassSeeder upserts by it, so renaming a seed never duplicates.
    @Column(name = "source_key", length = 64)
    private String sourceKey;

    // D8: the global class this homebrew class stands in for in its
    // campaign. PDF import resolves the global's name to this class.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "replaces_class_id")
    private CharacterClass replacesClass;

    // Hand-written rather than @AllArgsConstructor: the previous all-args
    // constructor's 4-arg shape is relied on by existing callers and tests
    // -- including a live controller path in ClassManagementService, not
    // just a seeder -- and widening it would break every one of them. New
    // fields are set with setters. Same pattern as Damage.java.
    public CharacterClass(Long id, Long campaignId, String name, List<Feature> features) {
        this.id = id;
        this.campaignId = campaignId;
        this.name = name;
        this.features = features;
    }

    public boolean isGlobal() {
        return campaignId == null;
    }

    @Override
    public void adopt(Feature feature) {
        feature.setCharacterClass(this);
    }

    // The SRD class whose rules this class follows: its own source key, or
    // the one it replaces. Null for a fully custom class. Used where rules
    // depend on which SRD class this is (prepared casters, rounding).
    public String rulesKey() {
        if (sourceKey != null) {
            return sourceKey;
        }
        return replacesClass == null ? null : replacesClass.getSourceKey();
    }
}
