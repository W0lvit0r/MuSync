package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "features")
public class Feature implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "class_id")
    private CharacterClass characterClass;

    private int level;

    private String description;

    // Short display label (BE-1). Distinct from description, which stays the
    // long-form text. The "Unnamed" default exists only so the hand-written
    // constructor below can keep the parameter list its ~100 existing callers
    // use -- it is safe in production only because every writer
    // (ClassManagementService, BarbarianClassSeeder) sets a real name:
    // validated on request paths, literal in the seeder. A new writer must
    // do the same.
    @Column(nullable = false, length = 120)
    private String name = "Unnamed";

    // Nullable: a purely passive feature (e.g. Unarmored Defense) has no
    // limited-use resource at all, so both maxUses and regainAt stay null
    // together -- enforced by ClassManagementService, not the schema.
    // TEMPORARY bridge for V32 (which drops max_uses and copies it to
    // uses_flat): Task 3 replaces this with the real uses model. Mapped to
    // uses_flat so ddl-auto=validate passes and existing behavior is
    // unchanged.
    @Column(name = "uses_flat")
    private Integer maxUses;

    @Enumerated(EnumType.STRING)
    private RegainAt regainAt;

    // D1. Defaults to GRANTED so the ~100 existing constructor callers keep
    // producing what they always did.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private FeatureKind kind = FeatureKind.GRANTED;

    // Owner when the feature belongs to a subclass (characterClass is then null).
    @ManyToOne
    @JoinColumn(name = "subclass_id")
    private Subclass subclass;

    // Owner when the feature belongs to a species (species D1); the other
    // owner columns are then null.
    @ManyToOne
    @JoinColumn(name = "species_id")
    private Species species;

    // Owner when the feature belongs to a feat (feats D1).
    @ManyToOne
    @JoinColumn(name = "feat_id")
    private Feat feat;

    // Owner of an OPTION: its CHOICE feature (D2). characterClass and
    // subclass are both null then.
    @ManyToOne
    @JoinColumn(name = "parent_feature_id")
    private Feature parentFeature;

    @OneToMany(mappedBy = "parentFeature", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("id ASC")
    private List<Feature> options = new ArrayList<>();

    @OneToMany(mappedBy = "feature", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("level ASC")
    private List<FeaturePickCount> pickCounts = new ArrayList<>();

    // Feats D7: what a CHOICE ("Selection") picks. Set on every CHOICE (V31
    // backfilled OPTIONS), null on every other kind (V31 CHECK).
    @Enumerated(EnumType.STRING)
    @Column(name = "selection_type", length = 16)
    private SelectionType selectionType;

    // Ability Selection only.
    @Enumerated(EnumType.STRING)
    @Column(name = "ability_purpose", length = 16)
    private AbilityPurpose abilityPurpose;

    @Column(name = "allow_repeat", nullable = false)
    private boolean allowRepeat;

    @ElementCollection
    @CollectionTable(name = "feature_selection_abilities", joinColumns = @JoinColumn(name = "feature_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "ability", length = 16)
    @Fetch(FetchMode.SUBSELECT)
    private Set<Ability> selectionAbilities = new HashSet<>();

    // Spells Selection only: the exact spell level, and optionally the class
    // whose spell lists (in the character's campaign) a spell must be on.
    @Column(name = "spell_level")
    private Integer spellLevel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "spell_class_id")
    private CharacterClass spellClass;

    // The class, subclass, species or feat at the top of this feature's tree.
    public FeatureRoot root() {
        if (parentFeature != null) {
            return parentFeature.root();
        }
        if (characterClass != null) {
            return characterClass;
        }
        if (subclass != null) {
            return subclass;
        }
        return species != null ? species : feat;
    }

    // Loaded with one subselect for all loaded features (BE-4, MUSYNC-231) --
    // same pattern as CatalogItem.actions/passives -- so a character's
    // feature actions don't query per feature. Left un-fetch-joined with
    // CharacterClass.features in the same query on purpose: two List
    // collections fetch-joined together throws MultipleBagFetchException at
    // context startup.
    @OneToMany(mappedBy = "feature", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    private List<Action> actions;

    @OneToMany(mappedBy = "feature", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    private List<Passive> passives;

    // Hand-written instead of @AllArgsConstructor: keeps the parameter list
    // the ~100 existing callers use. name stays at its default.
    public Feature(Long id, CharacterClass characterClass, int level, String description,
                    Integer maxUses, RegainAt regainAt, List<Action> actions, List<Passive> passives) {
        this.id = id;
        this.characterClass = characterClass;
        this.level = level;
        this.description = description;
        this.maxUses = maxUses;
        this.regainAt = regainAt;
        this.actions = actions;
        this.passives = passives;
    }
}
