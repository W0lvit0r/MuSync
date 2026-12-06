package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SpellChoiceAccess;
import org.wolvitor.enums.UsesSource;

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

    @Column(columnDefinition = "TEXT")
    private String description;

    // Short display label (BE-1). Distinct from description, which stays the
    // long-form text. The "Unnamed" default exists only so the hand-written
    // constructor below can keep the parameter list its ~100 existing callers
    // use -- it is safe in production only because every writer
    // (ClassManagementService, SubclassSelectionSeeder, the SRD content
    // seeders) sets a real name: validated on request paths, from the seed
    // data in the seeders. A new writer must do the same.
    @Column(nullable = false, length = 120)
    private String name = "Unnamed";

    // Nullable: a purely passive feature (e.g. Unarmored Defense) has no
    // limited-use resource at all, so both usesSource and regainAt stay null
    // together -- enforced by ClassManagementService, not the schema.
    @Enumerated(EnumType.STRING)
    private RegainAt regainAt;

    // Seeding spec D3. usesSource null = no limited-use resource (regainAt is
    // then null too, enforced by FeatureTreeOperations). The pairing rules per
    // source live in FeatureTreeOperations.validateUses.
    @Enumerated(EnumType.STRING)
    @Column(name = "uses_source", length = 16)
    private UsesSource usesSource;

    @Column(name = "uses_flat")
    private Integer usesFlat;

    @Enumerated(EnumType.STRING)
    @Column(name = "uses_ability", length = 16)
    private Ability usesAbility;

    @Column(name = "uses_per_level_multiplier")
    private Integer usesPerLevelMultiplier;

    @OneToMany(mappedBy = "feature", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("level ASC")
    private List<FeatureUseRow> useRows = new ArrayList<>();

    // Seeding spec D4: PROFICIENCY Selections only.
    @Enumerated(EnumType.STRING)
    @Column(name = "proficiency_category", length = 16)
    private ProficiencyCategory proficiencyCategory;

    // Character creation B2: PROFICIENCY Selections only. null = FULL.
    @Enumerated(EnumType.STRING)
    @Column(name = "proficiency_level", length = 16)
    private ProficencyLevel proficiencyLevel;

    // B2: class features only. null = ANY.
    @Enumerated(EnumType.STRING)
    @Column(name = "class_scope", length = 16)
    private ClassScope classScope;

    // B10: an EXPERTISE choice that only offers skills the character is proficient in.
    @Column(name = "requires_proficiency", nullable = false)
    private boolean requiresProficiency;

    // B2b F9: PROFICIENCY choices only; a second category the picks may come from
    // (Skilled: skills or tools). null = one category.
    @Enumerated(EnumType.STRING)
    @Column(name = "second_proficiency_category", length = 16)
    private ProficiencyCategory secondProficiencyCategory;

    // B2b F8: ABILITY choices only; each picked ability also grants that saving throw (Resilient).
    @Column(name = "grants_saving_throw", nullable = false)
    private boolean grantsSavingThrow;

    // B2: the allowed list; empty = any value of the category.
    @OneToMany(mappedBy = "feature", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("id ASC")
    private List<FeatureSelectionValue> allowedValues = new ArrayList<>();

    // Seeding spec D13: stable seed identity ("barbarian.rage"); null on
    // everything the seeders don't own. Never exposed for writing.
    @Column(name = "source_key", length = 64)
    private String sourceKey;

    public boolean hasUses() {
        return usesSource != null;
    }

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

    // Owner when the feature belongs to a background (Part C1).
    @ManyToOne
    @JoinColumn(name = "background_id")
    private Background background;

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

    // B3a S6: Spells Selection only; the pickable spells are limited to rituals / attack-roll spells.
    @Column(name = "ritual_only", nullable = false)
    private boolean ritualOnly;

    @Column(name = "attack_roll_only", nullable = false)
    private boolean attackRollOnly;

    // B3a S8: how the picked spells are available. null = ALWAYS.
    @Enumerated(EnumType.STRING)
    @Column(name = "spell_access", length = 16)
    private SpellChoiceAccess spellAccess;

    // LIMITED only: uses per pick and when they come back (SHORT_REST or LONG_REST, V40 CHECK).
    @Column(name = "spell_uses")
    private Integer spellUses;

    @Enumerated(EnumType.STRING)
    @Column(name = "spell_regain_at", length = 16)
    private RegainAt spellRegainAt;

    // The class, subclass, species, feat or background at the top of this feature's tree.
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
        if (species != null) {
            return species;
        }
        return feat != null ? feat : background;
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
        // Legacy parameter: a flat count. ~100 callers rely on this shape.
        if (maxUses != null) {
            this.usesSource = UsesSource.FLAT;
            this.usesFlat = maxUses;
        }
        this.regainAt = regainAt;
        this.actions = actions;
        this.passives = passives;
    }
}
