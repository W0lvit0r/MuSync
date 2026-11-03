package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Modifications.entities.CharacterValueModification;
import org.wolvitor.Modifications.entities.SavingThrowModification;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AlignmentEnum;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.SizeEnum;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Deliberately no @AllArgsConstructor -- with ~75 fields a positional
// constructor would be unreadable and error-prone. Built via the no-arg
// constructor + setters everywhere; the five PDF importers each set their
// own slice of fields onto one shared instance.
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "characters")
public class Character {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Column(name = "owner_id")
    private Long ownerId;

    // --- Identity ---
    private String name;
    private String species;
    private String background;
    private String gender;
    private String age;

    @Enumerated(EnumType.STRING)
    private SizeEnum size;

    // D9: the linked leaf species; `species` above stays the raw PDF text.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "species_id")
    private Species linkedSpecies;

    // D11: chosen when the link is set, never recalculated.
    @Enumerated(EnumType.STRING)
    @Column(name = "species_spellcasting_ability", length = 32)
    private Ability speciesSpellcastingAbility;

    // Part C2: the linked background; `background` above stays free text (the
    // PDF's, or the linked background's name).
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "background_id")
    private Background linkedBackground;

    // Part C2 P4: proficiencies taken in place of the background's duplicates.
    @OneToMany(mappedBy = "character", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("id ASC")
    private List<CharacterBackgroundReplacement> backgroundReplacements = new ArrayList<>();

    // V46: the backgrounds this character has received gold from. A
    // background's gold comes only the first time the character takes it.
    @ElementCollection
    @CollectionTable(name = "character_background_gold", joinColumns = @JoinColumn(name = "character_id"))
    @Column(name = "background_id", nullable = false)
    private Set<Long> goldBackgroundIds = new HashSet<>();

    private String height;
    private String weight;

    @Enumerated(EnumType.STRING)
    private AlignmentEnum alignment;

    private String faith;
    private String skin;
    private String eyes;
    private String hair;

    // --- Abilities ---
    private Integer strength;
    private Integer dexterity;
    private Integer constitution;
    private Integer intelligence;
    private Integer wisdom;
    private Integer charisma;

    // --- Saving throws ---
    private Integer savingThrowStrength;
    private Integer savingThrowDexterity;
    private Integer savingThrowConstitution;
    private Integer savingThrowIntelligence;
    private Integer savingThrowWisdom;
    private Integer savingThrowCharisma;

    private boolean savingThrowStrengthProficient;
    private boolean savingThrowDexterityProficient;
    private boolean savingThrowConstitutionProficient;
    private boolean savingThrowIntelligenceProficient;
    private boolean savingThrowWisdomProficient;
    private boolean savingThrowCharismaProficient;

    private Integer proficiencyBonus;

    // --- Modifications ---
    // Ability Score / Armor Class / Initiative Modifications, owned directly
    // by Character, same as Saving Throw Modifications just below. Skill
    // Modifications instead live on CharacterSkill (each skill owns its own
    // list), and Speed/Sense Modifications live on SpeedEntry/SenseEntry
    // (each entry owns its own list).
    @OneToMany(mappedBy = "character", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CharacterValueModification> valueModifications = new ArrayList<>();

    @OneToMany(mappedBy = "character", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SavingThrowModification> savingThrowModifications = new ArrayList<>();

    // --- Skills & classes ---
    @OneToMany(mappedBy = "character", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<CharacterSkill> skills = new HashSet<>();

    @OneToMany(mappedBy = "character", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Class> classes = new ArrayList<>();

    // Feats D10: one row per feat the PDF lists, in PDF order; a repeatable
    // feat can appear more than once. D17: the importer replaces them all.
    @OneToMany(mappedBy = "character", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("position ASC")
    private List<CharacterFeat> feats = new ArrayList<>();

    // Character creation B1: picks of class / subclass / species choices.
    @OneToMany(mappedBy = "character", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<CharacterPick> picks = new ArrayList<>();

    // --- Battle ---
    private Integer maxHp;
    private Integer currentHp;
    private Integer tempHp;
    private Integer initiative;
    private Integer armorClass;

    @ElementCollection
    @CollectionTable(name = "character_defenses", joinColumns = @JoinColumn(name = "character_id"))
    private List<DefenseEntry> defenses = new ArrayList<>();

    // --- Movement & Senses (Modifications) ---
    // Sparse lists (MUSYNC-139): one row per type the character actually
    // has. Replaces the always-present zero-defaulted scalar fields this
    // used to be (see git history).
    @OneToMany(mappedBy = "character", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SpeedEntry> speeds = new ArrayList<>();

    @OneToMany(mappedBy = "character", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SenseEntry> senses = new ArrayList<>();

    // --- Passives ---
    private Integer passivePerception;
    private Integer passiveInsight;
    private Integer passiveInvestigation;

    // --- Not imported this epic; exist with defaults only ---
    private boolean heroicInspiration;
    private Integer deathSaveSuccesses = 0;
    private Integer deathSaveFailures = 0;

    @ElementCollection
    @CollectionTable(name = "character_conditions", joinColumns = @JoinColumn(name = "character_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "condition")
    private Set<Conditions> conditions = new HashSet<>();

    private Integer strain = 0;
    private Integer tenacity = 10;

    // --- Proficiencies & languages ---
    // MUSYNC-118/119: replaces the plain-string blob these four used to
    // be (see git history) with structured, typed sets -- one row per
    // proficiency, matching the character_defenses/character_conditions
    // @ElementCollection pattern above.
    @ElementCollection
    @CollectionTable(name = "character_armor_proficiencies", joinColumns = @JoinColumn(name = "character_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "proficiency")
    private Set<ArmorProficiency> armorProficiencies = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "character_weapon_proficiencies", joinColumns = @JoinColumn(name = "character_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "proficiency")
    private Set<WeaponProficiency> weaponProficiencies = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "character_tool_proficiencies", joinColumns = @JoinColumn(name = "character_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "proficiency")
    private Set<ToolProficiency> toolProficiencies = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "character_languages", joinColumns = @JoinColumn(name = "character_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "language")
    private Set<Language> languages = new HashSet<>();

    // --- Inventory ---
    private Integer copper;
    private Integer silver;
    private Integer gold;
    private Integer electrum;
    private Integer platinum;
    private Integer carriedWeight;
    private Integer encumberedWeight;
    private Integer pushWeight;

    @Column(columnDefinition = "TEXT")
    private String items;

    @Column(columnDefinition = "TEXT")
    private String attunedItems;

    // --- Import bookkeeping ---
    private boolean manualReview;

    // Character creation B2a D10: created by the PDF import, so its stored
    // numbers are the PDF's final ones and "Imported adjustment" rows apply.
    @Column(nullable = false)
    private boolean imported;

    @Column(columnDefinition = "TEXT")
    private String manualReviewReason;
}
