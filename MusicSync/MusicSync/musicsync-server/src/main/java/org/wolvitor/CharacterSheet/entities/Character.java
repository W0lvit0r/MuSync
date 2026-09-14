package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.Modifications.entities.CharacterValueModification;
import org.wolvitor.enums.AlignmentEnum;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.SizeEnum;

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

    // Not @Lob -- see NotePage.content's comment for why: on Postgres a
    // @Lob String maps to a JDBC CLOB backed by server-side Large Objects,
    // which blow up outside a transaction. columnDefinition alone gets a
    // plain `text` column bound as an ordinary string.
    @Column(columnDefinition = "TEXT")
    private String savingThrowModifiers;

    private Integer proficiencyBonus;

    // --- Modifications ---
    // Ability Score / Armor Class / Initiative Modifications only (MUSYNC-137);
    // Saving Throw (Task 9), Skill (Task 12), Speed and Sense (Task 5)
    // Modifications each live on their own more specific owner instead.
    @OneToMany(mappedBy = "character", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CharacterValueModification> valueModifications = new ArrayList<>();

    // --- Skills & classes ---
    @OneToMany(mappedBy = "character", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<CharacterSkill> skills = new HashSet<>();

    @OneToMany(mappedBy = "character", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Class> classes = new ArrayList<>();

    // --- Battle ---
    private Integer maxHp;
    private Integer currentHp;
    private Integer tempHp;
    private Integer initiative;
    private Integer armorClass;

    @ElementCollection
    @CollectionTable(name = "character_defenses", joinColumns = @JoinColumn(name = "character_id"))
    private List<DefenseEntry> defenses = new ArrayList<>();

    // --- Movement ---
    private Integer walkingSpeed = 0;
    private Integer climbingSpeed = 0;
    private Integer swimmingSpeed = 0;
    private Integer flyingSpeed = 0;
    private Integer burrowingSpeed = 0;

    // --- Senses ---
    private Integer darkvision = 0;
    private Integer truesight = 0;
    private Integer tremorsense = 0;

    // --- Movement & Senses (Modifications) ---
    // Sparse lists (MUSYNC-139): one row per type the character actually
    // has. Task 6 removes the always-present zero-defaulted scalar fields
    // above once BattleDefensesImporter is rewritten to populate these
    // instead.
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
    @Column(columnDefinition = "TEXT")
    private String armorProficiencies;

    @Column(columnDefinition = "TEXT")
    private String weaponProficiencies;

    @Column(columnDefinition = "TEXT")
    private String toolProficiencies;

    @Column(columnDefinition = "TEXT")
    private String languages;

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

    @Column(columnDefinition = "TEXT")
    private String manualReviewReason;
}
