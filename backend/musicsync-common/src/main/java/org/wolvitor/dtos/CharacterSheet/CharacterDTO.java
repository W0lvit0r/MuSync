package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AlignmentEnum;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.CreatureType;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.SizeEnum;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import java.util.List;
import java.util.Set;

// Mirrors the Character entity field-for-field (see Task 3) except for
// relations, which are flattened to nested DTOs / plain ids rather than
// re-exposing JPA entities over the wire.
@Getter
@Setter
@NoArgsConstructor
public class CharacterDTO {
    private Long id;
    private Long campaignId;
    private Long ownerId;

    private String name;
    private String species;
    // Species D9/D11: the linked species (species above is the raw PDF text),
    // its creature type read through, and the ability chosen at link time.
    private Long speciesId;
    private String linkedSpeciesName;
    private CreatureType creatureType;
    private Ability speciesSpellcastingAbility;
    // Feats D18: the character's feats with their picks, read-only.
    private List<CharacterFeatDTO> feats;
    private String background;
    // Part C2: the linked background's granted parts and picked options; empty without a link.
    private List<BackgroundFeatureDTO> backgroundFeatures = List.of();
    private String gender;
    private String age;
    private SizeEnum size;
    private String height;
    private String weight;
    private AlignmentEnum alignment;
    private String faith;
    private String skin;
    private String eyes;
    private String hair;

    private CalculatedValueDTO strength;
    private CalculatedValueDTO dexterity;
    private CalculatedValueDTO constitution;
    private CalculatedValueDTO intelligence;
    private CalculatedValueDTO wisdom;
    private CalculatedValueDTO charisma;

    private CalculatedValueDTO savingThrowStrength;
    private CalculatedValueDTO savingThrowDexterity;
    private CalculatedValueDTO savingThrowConstitution;
    private CalculatedValueDTO savingThrowIntelligence;
    private CalculatedValueDTO savingThrowWisdom;
    private CalculatedValueDTO savingThrowCharisma;
    private boolean savingThrowStrengthProficient;
    private boolean savingThrowDexterityProficient;
    private boolean savingThrowConstitutionProficient;
    private boolean savingThrowIntelligenceProficient;
    private boolean savingThrowWisdomProficient;
    private boolean savingThrowCharismaProficient;
    private CalculatedValueDTO proficiencyBonus;

    private List<CharacterSkillDTO> skills;
    private List<ClassDTO> classes;

    private CalculatedValueDTO maxHp;
    private Integer currentHp;
    private Integer tempHp;
    private CalculatedValueDTO initiative;
    private CalculatedValueDTO armorClass;
    private List<DefenseEntryDTO> defenses;
    private List<SpeedEntryDTO> speeds;
    private List<SenseEntryDTO> senses;

    private CalculatedValueDTO passivePerception;
    private CalculatedValueDTO passiveInsight;
    private CalculatedValueDTO passiveInvestigation;

    private boolean heroicInspiration;
    private Integer deathSaveSuccesses;
    private Integer deathSaveFailures;
    private Set<Conditions> conditions;
    private Integer strain;
    private Integer tenacity;

    private Set<ArmorProficiency> armorProficiencies;
    private Set<WeaponProficiency> weaponProficiencies;
    private Set<ToolProficiency> toolProficiencies;
    private Set<Language> languages;

    private Integer copper;
    private Integer silver;
    private Integer gold;
    private Integer electrum;
    private Integer platinum;
    private Integer carriedWeight;
    // Derived from STR and size (A4); replaces the imported encumbered/push values.
    private Integer carryingCapacity;
    private Integer pushDragLift;
    private String items;
    private String attunedItems;

    private boolean manualReview;
    private String manualReviewReason;
}
