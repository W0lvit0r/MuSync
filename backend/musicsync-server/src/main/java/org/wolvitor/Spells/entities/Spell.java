package org.wolvitor.Spells.entities;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellClassification;
import org.wolvitor.enums.SpellSchool;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "spells")
public class Spell {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // null = global SRD spell (seeded only by the seeder, SrdSpellSeedApplier;
    // the unauthenticated import endpoint that used to seed these was retired);
    // non-null = homebrew spell scoped to that campaign. Plain Long, not
    // @ManyToOne -- matches CharacterClass.campaignId's convention
    // (unenforced FK, checked against CampaignRepository in the service
    // layer). No DB unique constraint on (campaignId, name): ANSI SQL
    // treats multiple NULLs as distinct in a unique index, so it couldn't
    // stop two global spells sharing a name anyway -- enforced in the
    // service instead, via existsByCampaignId...NameIgnoreCase.
    private Long campaignId;

    private String name;

    private int level;

    @Enumerated(EnumType.STRING)
    private SpellSchool school;

    @Enumerated(EnumType.STRING)
    private CastingTime castingTime;

    private int castingTimeAmount;

    @Enumerated(EnumType.STRING)
    private RangeType rangeType;

    private Integer rangeFeet;

    @Enumerated(EnumType.STRING)
    private AreaOfEffectShape areaOfEffectShape;

    private Integer areaOfEffectSize;

    private Integer areaOfEffectSize2;

    private boolean verbalComponent;

    private boolean somaticComponent;

    private boolean materialComponent;

    @Column(columnDefinition = "TEXT")
    private String materialDescription;

    private boolean concentration;

    private boolean ritual;

    private int duration;

    @Enumerated(EnumType.STRING)
    private DurationUnit durationUnit;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "TEXT")
    private String higherLevelDescription;

    // Named "attackRoll", not "isAttackRoll" -- Lombok's is-prefix getter
    // special-casing is a known Jackson footgun in this codebase (see
    // Action.attack). Lombok generates isAttackRoll()/setAttackRoll(boolean).
    private boolean attackRoll;

    // The ability the TARGET saves with. Independent of attackRoll: four
    // SRD spells set both. Null means the spell calls for no save.
    @Enumerated(EnumType.STRING)
    private Ability saveAbility;

    // SUBSELECT, not JOIN: a spell list read pulls hundreds of spells at
    // once, and per-spell damage queries are exactly the N+1 the
    // conditions epic already had to fix. Matches Action.damages.
    @OneToMany(mappedBy = "spell", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("id")
    private List<Damage> damages = new ArrayList<>();

    // The base number of targets, which an upcast row's targetCount
    // modifies. Defaults to 1. Note that Open5e's own target_count is
    // unreliable as a source -- it reports 1 for Magic Missile, which
    // fires three darts -- so imported values are flagged for the
    // verification pass rather than trusted.
    @Column(nullable = false)
    private Integer targetCount = 1;

    @OneToMany(mappedBy = "spell", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("level ASC")
    private List<SpellUpcastRow> upcastRows = new ArrayList<>();

    // B3a S1: the standard class lists this spell is on (class_spells); global.
    // Spell owns the join table; a class's side is never navigated.
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "class_spells",
            joinColumns = @JoinColumn(name = "spell_id"),
            inverseJoinColumns = @JoinColumn(name = "class_id"))
    private Set<CharacterClass> castingClasses = new HashSet<>();

    // Hand-written rather than @AllArgsConstructor: the previous all-args
    // constructor's shape is relied on by existing callers and tests
    // (CharacterSpellRepositoryTest, CharacterSpellServiceTest), and
    // widening it would break every one of them. New fields (attackRoll,
    // saveAbility, damages) are set with setters instead.
    public Spell(Long id, Long campaignId, String name, int level, SpellSchool school, CastingTime castingTime,
                 int castingTimeAmount, RangeType rangeType, Integer rangeFeet, AreaOfEffectShape areaOfEffectShape,
                 Integer areaOfEffectSize, Integer areaOfEffectSize2, boolean verbalComponent,
                 boolean somaticComponent, boolean materialComponent, String materialDescription,
                 boolean concentration, boolean ritual, int duration, DurationUnit durationUnit, String description,
                 String higherLevelDescription) {
        this.id = id;
        this.campaignId = campaignId;
        this.name = name;
        this.level = level;
        this.school = school;
        this.castingTime = castingTime;
        this.castingTimeAmount = castingTimeAmount;
        this.rangeType = rangeType;
        this.rangeFeet = rangeFeet;
        this.areaOfEffectShape = areaOfEffectShape;
        this.areaOfEffectSize = areaOfEffectSize;
        this.areaOfEffectSize2 = areaOfEffectSize2;
        this.verbalComponent = verbalComponent;
        this.somaticComponent = somaticComponent;
        this.materialComponent = materialComponent;
        this.materialDescription = materialDescription;
        this.concentration = concentration;
        this.ritual = ritual;
        this.duration = duration;
        this.durationUnit = durationUnit;
        this.description = description;
        this.higherLevelDescription = higherLevelDescription;
    }

    // Derived on every read, never a column: storing it would let the
    // stored value drift from the two fields it is computed from.
    @Transient
    public SpellClassification getClassification() {
        return SpellClassification.of(attackRoll, saveAbility);
    }
}
