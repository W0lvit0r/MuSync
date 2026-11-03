package org.wolvitor.CharacterSheet.utils;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.derived.ActiveFeatureResolver;
import org.wolvitor.CharacterSheet.derived.CharacterChoices;
import org.wolvitor.CharacterSheet.derived.Derived;
import org.wolvitor.CharacterSheet.derived.DerivedSheet;
import org.wolvitor.CharacterSheet.derived.PickIndex;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Modifications.entities.Modification;
import org.wolvitor.dtos.CharacterSheet.BackgroundFeatureDTO;
import org.wolvitor.dtos.CharacterSheet.CalculatedValueDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterSkillDTO;
import org.wolvitor.dtos.CharacterSheet.ClassDTO;
import org.wolvitor.dtos.CharacterSheet.DefenseEntryDTO;
import org.wolvitor.dtos.CharacterSheet.ModificationDTO;
import org.wolvitor.dtos.CharacterSheet.SenseEntryDTO;
import org.wolvitor.dtos.CharacterSheet.SpeedEntryDTO;
import org.wolvitor.dtos.CharacterSheet.SpellClassDTO;
import org.wolvitor.enums.Ability;

import java.util.List;
import java.util.Set;

// Spring-managed assembler: the sheet's values all come from SheetCalculator's
// read-time derivation (derived-sheet-values D9); the entity's stored
// inputs are not read back as final values.
@Component
@RequiredArgsConstructor
public class CharacterDtoAssembler {

    private final SheetCalculator sheetCalculator;

    public CharacterDTO toDto(Character entity) {
        if (entity == null) {
            return null;
        }
        DerivedSheet sheet = sheetCalculator.derive(entity);
        CharacterDTO dto = new CharacterDTO();
        dto.setId(entity.getId());
        dto.setCampaignId(entity.getCampaignId());
        dto.setOwnerId(entity.getOwnerId());

        dto.setName(entity.getName());
        dto.setSpecies(entity.getSpecies());
        Species linkedSpecies = entity.getLinkedSpecies();
        dto.setSpeciesId(linkedSpecies == null ? null : linkedSpecies.getId());
        dto.setLinkedSpeciesName(linkedSpecies == null ? null : linkedSpecies.getName());
        dto.setCreatureType(linkedSpecies == null ? null : linkedSpecies.getCreatureType());
        dto.setSpeciesSpellcastingAbility(entity.getSpeciesSpellcastingAbility());
        dto.setBackground(entity.getBackground());
        dto.setBackgroundFeatures(backgroundFeatures(entity));
        dto.setGender(entity.getGender());
        dto.setAge(entity.getAge());
        dto.setSize(sheet.size());
        dto.setHeight(entity.getHeight());
        dto.setWeight(entity.getWeight());
        dto.setAlignment(entity.getAlignment());
        dto.setFaith(entity.getFaith());
        dto.setSkin(entity.getSkin());
        dto.setEyes(entity.getEyes());
        dto.setHair(entity.getHair());

        dto.setStrength(toDto(sheet.abilityScores().get(Ability.STR)));
        dto.setDexterity(toDto(sheet.abilityScores().get(Ability.DEX)));
        dto.setConstitution(toDto(sheet.abilityScores().get(Ability.CON)));
        dto.setIntelligence(toDto(sheet.abilityScores().get(Ability.INT)));
        dto.setWisdom(toDto(sheet.abilityScores().get(Ability.WIS)));
        dto.setCharisma(toDto(sheet.abilityScores().get(Ability.CHA)));

        dto.setSavingThrowStrength(toDto(sheet.savingThrows().get(Ability.STR)));
        dto.setSavingThrowDexterity(toDto(sheet.savingThrows().get(Ability.DEX)));
        dto.setSavingThrowConstitution(toDto(sheet.savingThrows().get(Ability.CON)));
        dto.setSavingThrowIntelligence(toDto(sheet.savingThrows().get(Ability.INT)));
        dto.setSavingThrowWisdom(toDto(sheet.savingThrows().get(Ability.WIS)));
        dto.setSavingThrowCharisma(toDto(sheet.savingThrows().get(Ability.CHA)));
        dto.setSavingThrowStrengthProficient(sheet.savingThrowProficient().get(Ability.STR));
        dto.setSavingThrowDexterityProficient(sheet.savingThrowProficient().get(Ability.DEX));
        dto.setSavingThrowConstitutionProficient(sheet.savingThrowProficient().get(Ability.CON));
        dto.setSavingThrowIntelligenceProficient(sheet.savingThrowProficient().get(Ability.INT));
        dto.setSavingThrowWisdomProficient(sheet.savingThrowProficient().get(Ability.WIS));
        dto.setSavingThrowCharismaProficient(sheet.savingThrowProficient().get(Ability.CHA));
        dto.setProficiencyBonus(toDto(sheet.proficiencyBonus()));

        // The entry the calculator treats as first (saves, full first-level die): the first flagged one.
        Class firstClass = entity.getClasses().stream().filter(Class::isFirstClass).findFirst().orElse(null);
        dto.setSkills(entity.getSkills().stream().map(skill -> toSkillDto(skill, sheet)).toList());
        dto.setClasses(entity.getClasses().stream().map(cls -> toClassDto(cls, firstClass)).toList());

        dto.setMaxHp(toDto(sheet.maxHp()));
        dto.setCurrentHp(entity.getCurrentHp());
        dto.setTempHp(entity.getTempHp());
        dto.setInitiative(toDto(sheet.initiative()));
        dto.setArmorClass(toDto(sheet.armorClass()));
        dto.setDefenses(entity.getDefenses().stream()
                .map(d -> new DefenseEntryDTO(d.getDefenseType(), d.getDefendable()))
                .toList());
        dto.setSpeeds(sheet.speeds().stream()
                .map(e -> new SpeedEntryDTO(e.type(), e.derived().value(), toModificationDtos(e.derived().modifications())))
                .toList());
        dto.setSenses(sheet.senses().stream()
                .map(e -> new SenseEntryDTO(e.type(), e.derived().value(), toModificationDtos(e.derived().modifications())))
                .toList());

        dto.setPassivePerception(toDto(sheet.passivePerception()));
        dto.setPassiveInsight(toDto(sheet.passiveInsight()));
        dto.setPassiveInvestigation(toDto(sheet.passiveInvestigation()));

        dto.setHeroicInspiration(entity.isHeroicInspiration());
        dto.setDeathSaveSuccesses(entity.getDeathSaveSuccesses());
        dto.setDeathSaveFailures(entity.getDeathSaveFailures());
        dto.setConditions(entity.getConditions());
        dto.setStrain(entity.getStrain());
        dto.setTenacity(entity.getTenacity());

        dto.setArmorProficiencies(sheet.armorProficiencies());
        dto.setWeaponProficiencies(sheet.weaponProficiencies());
        dto.setToolProficiencies(sheet.toolProficiencies());
        dto.setLanguages(sheet.languages());

        dto.setCopper(entity.getCopper());
        dto.setSilver(entity.getSilver());
        dto.setGold(entity.getGold());
        dto.setElectrum(entity.getElectrum());
        dto.setPlatinum(entity.getPlatinum());
        dto.setCarriedWeight(entity.getCarriedWeight());
        dto.setCarryingCapacity(sheet.carryingCapacity());
        dto.setPushDragLift(sheet.pushDragLift());
        dto.setItems(entity.getItems());
        dto.setAttunedItems(entity.getAttunedItems());

        // Feats D18: read-only here. Their score-increase picks are applied to the
        // scores above by SheetCalculator (character creation B2a D2). B2b P8:
        // only the active feats are on the sheet.
        dto.setFeats(CharacterFeatsMapper.toDtos(CharacterChoices.activeFeats(entity)));
        dto.setManualReview(entity.isManualReview());
        dto.setManualReviewReason(entity.getManualReviewReason());

        return dto;
    }

    // Part C2: without a link neither the background nor the picks are read.
    private static List<BackgroundFeatureDTO> backgroundFeatures(Character entity) {
        if (entity.getLinkedBackground() == null) {
            return List.of();
        }
        return ActiveFeatureResolver.backgroundFeatures(entity.getLinkedBackground(), PickIndex.of(entity.getPicks()))
                .map(feature -> {
                    BackgroundFeatureDTO dto = new BackgroundFeatureDTO();
                    dto.setName(feature.getName());
                    dto.setDescription(feature.getDescription());
                    return dto;
                }).toList();
    }

    // A null Derived (value not derivable) stays a null field.
    private CalculatedValueDTO toDto(Derived derived) {
        return derived == null ? null
                : new CalculatedValueDTO(derived.value(), toModificationDtos(derived.modifications()));
    }

    private List<ModificationDTO> toModificationDtos(List<? extends Modification> modifications) {
        return modifications.stream()
                .map(m -> new ModificationDTO(m.getType(), m.getOrigin(), m.getValue(), m.getLabel()))
                .toList();
    }

    private CharacterSkillDTO toSkillDto(CharacterSkill skill, DerivedSheet sheet) {
        CharacterSkillDTO dto = new CharacterSkillDTO();
        dto.setId(skill.getId());
        dto.setSkillDefinitionId(skill.getSkillDefinition().getId());
        dto.setSkillName(skill.getSkillDefinition().getName());
        dto.setMainAbility(skill.getSkillDefinition().getMainAbility());
        dto.setViews(Set.copyOf(skill.getSkillDefinition().getViews()));
        dto.setProficiency(sheet.skillProficiency().get(skill));
        dto.setDisadvantage(skill.isDisadvantage());
        dto.setGoverningAbility(skill.getGoverningAbility());
        dto.setModifier(toDto(sheet.skills().get(skill)));
        return dto;
    }

    private ClassDTO toClassDto(Class characterClass, Class firstClass) {
        ClassDTO dto = new ClassDTO();
        dto.setId(characterClass.getId());
        CharacterClass linked = characterClass.getLinkedClass();
        dto.setClassId(linked == null ? null : linked.getId());
        dto.setClassName(characterClass.displayName());
        dto.setHitDie(linked == null ? null : linked.getHitDie());
        dto.setLevel(characterClass.getLevel());
        dto.setFirstClass(characterClass == firstClass);
        dto.setSpellcasting(characterClass.getSpellcasting().stream().map(this::toSpellClassDto).toList());
        return dto;
    }

    private SpellClassDTO toSpellClassDto(SpellClass spellClass) {
        SpellClassDTO dto = new SpellClassDTO();
        dto.setId(spellClass.getId());
        dto.setName(spellClass.getName());
        dto.setSpellcastingAbility(spellClass.getSpellcastingAbility());
        dto.setSpellSaveDC(spellClass.getSpellSaveDC());
        dto.setSpellAttackBonus(spellClass.getSpellAttackBonus());
        return dto;
    }
}
