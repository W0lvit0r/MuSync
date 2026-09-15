package org.wolvitor.Spells.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "spells")
public class Spell {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // null = global SRD spell (seeded only by the Open5e importer);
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
}
