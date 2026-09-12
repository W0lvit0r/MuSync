package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.AlignmentEnum;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.SizeEnum;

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
    private String background;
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

    private Integer strength;
    private Integer dexterity;
    private Integer constitution;
    private Integer intelligence;
    private Integer wisdom;
    private Integer charisma;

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
    private String savingThrowModifiers;
    private Integer proficiencyBonus;

    private List<CharacterSkillDTO> skills;
    private List<ClassDTO> classes;

    private Integer maxHp;
    private Integer currentHp;
    private Integer tempHp;
    private Integer initiative;
    private Integer armorClass;
    private List<DefenseEntryDTO> defenses;

    private Integer walkingSpeed;
    private Integer climbingSpeed;
    private Integer swimmingSpeed;
    private Integer flyingSpeed;
    private Integer burrowingSpeed;

    private Integer darkvision;
    private Integer truesight;
    private Integer tremorsense;

    private Integer passivePerception;
    private Integer passiveInsight;
    private Integer passiveInvestigation;

    private boolean heroicInspiration;
    private Integer deathSaveSuccesses;
    private Integer deathSaveFailures;
    private Set<Conditions> conditions;
    private Integer strain;
    private Integer tenacity;

    private String armorProficiencies;
    private String weaponProficiencies;
    private String toolProficiencies;
    private String languages;

    private Integer copper;
    private Integer silver;
    private Integer gold;
    private Integer electrum;
    private Integer platinum;
    private Integer carriedWeight;
    private Integer encumberedWeight;
    private Integer pushWeight;
    private String items;
    private String attunedItems;

    private boolean manualReview;
    private String manualReviewReason;
}
