package org.wolvitor.CharacterSheet.utils;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.CharacterSheet.services.CharacterValueCalculator;
import org.wolvitor.CharacterSheet.services.SavingThrowCalculator;
import org.wolvitor.CharacterSheet.services.SkillCalculator;
import org.wolvitor.CharacterSheet.services.SpeedSenseCalculator;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Modifications.entities.Modification;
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
import org.wolvitor.enums.AdjustableValue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

// Converted from a static CharacterMapper to a Spring-managed assembler
// (matching SongRequestDtoAssembler's existing precedent in this codebase)
// because later tasks in this plan need to call the four Modification
// calculator services, which are Spring beans, not static utilities.
@Component
@RequiredArgsConstructor
public class CharacterDtoAssembler {

    private static final Map<Ability, Function<Character, Integer>> ABILITY_SCORE_READERS = Map.of(
            Ability.STR, Character::getStrength,
            Ability.DEX, Character::getDexterity,
            Ability.CON, Character::getConstitution,
            Ability.INT, Character::getIntelligence,
            Ability.WIS, Character::getWisdom,
            Ability.CHA, Character::getCharisma);

    private final CharacterValueCalculator characterValueCalculator;
    private final SavingThrowCalculator savingThrowCalculator;
    private final SpeedSenseCalculator speedSenseCalculator;
    private final SkillCalculator skillCalculator;

    public CharacterDTO toDto(Character entity) {
        if (entity == null) {
            return null;
        }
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
        dto.setGender(entity.getGender());
        dto.setAge(entity.getAge());
        dto.setSize(entity.getSize());
        dto.setHeight(entity.getHeight());
        dto.setWeight(entity.getWeight());
        dto.setAlignment(entity.getAlignment());
        dto.setFaith(entity.getFaith());
        dto.setSkin(entity.getSkin());
        dto.setEyes(entity.getEyes());
        dto.setHair(entity.getHair());

        dto.setStrength(calculatedAdjustableValue(entity, AdjustableValue.STRENGTH, entity.getStrength()));
        dto.setDexterity(calculatedAdjustableValue(entity, AdjustableValue.DEXTERITY, entity.getDexterity()));
        dto.setConstitution(calculatedAdjustableValue(entity, AdjustableValue.CONSTITUTION, entity.getConstitution()));
        dto.setIntelligence(calculatedAdjustableValue(entity, AdjustableValue.INTELLIGENCE, entity.getIntelligence()));
        dto.setWisdom(calculatedAdjustableValue(entity, AdjustableValue.WISDOM, entity.getWisdom()));
        dto.setCharisma(calculatedAdjustableValue(entity, AdjustableValue.CHARISMA, entity.getCharisma()));

        dto.setSavingThrowStrength(calculatedSavingThrow(entity, Ability.STR, entity.getSavingThrowStrength()));
        dto.setSavingThrowDexterity(calculatedSavingThrow(entity, Ability.DEX, entity.getSavingThrowDexterity()));
        dto.setSavingThrowConstitution(calculatedSavingThrow(entity, Ability.CON, entity.getSavingThrowConstitution()));
        dto.setSavingThrowIntelligence(calculatedSavingThrow(entity, Ability.INT, entity.getSavingThrowIntelligence()));
        dto.setSavingThrowWisdom(calculatedSavingThrow(entity, Ability.WIS, entity.getSavingThrowWisdom()));
        dto.setSavingThrowCharisma(calculatedSavingThrow(entity, Ability.CHA, entity.getSavingThrowCharisma()));
        dto.setSavingThrowStrengthProficient(entity.isSavingThrowStrengthProficient());
        dto.setSavingThrowDexterityProficient(entity.isSavingThrowDexterityProficient());
        dto.setSavingThrowConstitutionProficient(entity.isSavingThrowConstitutionProficient());
        dto.setSavingThrowIntelligenceProficient(entity.isSavingThrowIntelligenceProficient());
        dto.setSavingThrowWisdomProficient(entity.isSavingThrowWisdomProficient());
        dto.setSavingThrowCharismaProficient(entity.isSavingThrowCharismaProficient());
        dto.setProficiencyBonus(entity.getProficiencyBonus());

        dto.setSkills(entity.getSkills().stream().map(this::toSkillDto).toList());
        dto.setClasses(entity.getClasses().stream().map(this::toClassDto).toList());

        dto.setMaxHp(entity.getMaxHp());
        dto.setCurrentHp(entity.getCurrentHp());
        dto.setTempHp(entity.getTempHp());
        dto.setInitiative(calculatedAdjustableValue(entity, AdjustableValue.INITIATIVE, entity.getInitiative()));
        dto.setArmorClass(calculatedAdjustableValue(entity, AdjustableValue.ARMOR_CLASS, entity.getArmorClass()));
        dto.setDefenses(entity.getDefenses().stream()
                .map(d -> new DefenseEntryDTO(d.getDefenseType(), d.getDefendable()))
                .toList());
        dto.setSpeeds(entity.getSpeeds().stream().map(this::toSpeedEntryDto).toList());
        dto.setSenses(entity.getSenses().stream().map(this::toSenseEntryDto).toList());

        dto.setPassivePerception(entity.getPassivePerception());
        dto.setPassiveInsight(entity.getPassiveInsight());
        dto.setPassiveInvestigation(entity.getPassiveInvestigation());

        dto.setHeroicInspiration(entity.isHeroicInspiration());
        dto.setDeathSaveSuccesses(entity.getDeathSaveSuccesses());
        dto.setDeathSaveFailures(entity.getDeathSaveFailures());
        dto.setConditions(entity.getConditions());
        dto.setStrain(entity.getStrain());
        dto.setTenacity(entity.getTenacity());

        dto.setArmorProficiencies(entity.getArmorProficiencies());
        dto.setWeaponProficiencies(entity.getWeaponProficiencies());
        dto.setToolProficiencies(entity.getToolProficiencies());
        dto.setLanguages(entity.getLanguages());

        dto.setCopper(entity.getCopper());
        dto.setSilver(entity.getSilver());
        dto.setGold(entity.getGold());
        dto.setElectrum(entity.getElectrum());
        dto.setPlatinum(entity.getPlatinum());
        dto.setCarriedWeight(entity.getCarriedWeight());
        dto.setEncumberedWeight(entity.getEncumberedWeight());
        dto.setPushWeight(entity.getPushWeight());
        dto.setItems(entity.getItems());
        dto.setAttunedItems(entity.getAttunedItems());

        // Feats D18: read-only; nothing is applied to the values above (D19).
        dto.setFeats(CharacterFeatsMapper.toDtos(entity.getFeats()));
        dto.setManualReview(entity.isManualReview());
        dto.setManualReviewReason(entity.getManualReviewReason());

        return dto;
    }

    private CalculatedValueDTO calculatedAdjustableValue(Character entity, AdjustableValue slot, Integer rawValue) {
        if (rawValue == null) {
            return null;
        }
        List<ModificationDTO> modifications = toModificationDtos(entity.getValueModifications().stream()
                .filter(m -> m.getSlot() == slot)
                .toList());
        return new CalculatedValueDTO(characterValueCalculator.calculate(entity, slot), modifications);
    }

    private CalculatedValueDTO calculatedSavingThrow(Character entity, Ability ability, Integer rawModifier) {
        if (rawModifier == null) {
            return null;
        }
        List<ModificationDTO> modifications = toModificationDtos(entity.getSavingThrowModifications().stream()
                .filter(m -> m.getAbility() == ability)
                .toList());
        return new CalculatedValueDTO(savingThrowCalculator.calculate(entity, ability), modifications);
    }

    private SpeedEntryDTO toSpeedEntryDto(SpeedEntry entry) {
        return new SpeedEntryDTO(entry.getType(), speedSenseCalculator.calculate(entry), toModificationDtos(entry.getModifications()));
    }

    private SenseEntryDTO toSenseEntryDto(SenseEntry entry) {
        return new SenseEntryDTO(entry.getType(), speedSenseCalculator.calculate(entry), toModificationDtos(entry.getModifications()));
    }

    private List<ModificationDTO> toModificationDtos(List<? extends Modification> modifications) {
        return modifications.stream()
                .map(m -> new ModificationDTO(m.getType(), m.getOrigin(), m.getValue(), m.getLabel()))
                .toList();
    }

    private CharacterSkillDTO toSkillDto(CharacterSkill skill) {
        CharacterSkillDTO dto = new CharacterSkillDTO();
        dto.setId(skill.getId());
        dto.setSkillDefinitionId(skill.getSkillDefinition().getId());
        dto.setSkillName(skill.getSkillDefinition().getName());
        dto.setMainAbility(skill.getSkillDefinition().getMainAbility());
        dto.setViews(Set.copyOf(skill.getSkillDefinition().getViews()));
        dto.setProficiency(skill.getProficiency());
        dto.setDisadvantage(skill.isDisadvantage());
        dto.setGoverningAbility(skill.getGoverningAbility());
        dto.setModifier(calculatedSkillModifier(skill));
        return dto;
    }

    private CalculatedValueDTO calculatedSkillModifier(CharacterSkill skill) {
        Ability governingAbility = skill.getGoverningAbility();
        if (governingAbility == null) {
            return null;
        }
        Integer governingAbilityScore = ABILITY_SCORE_READERS.get(governingAbility).apply(skill.getCharacter());
        if (governingAbilityScore == null) {
            return null;
        }
        return new CalculatedValueDTO(skillCalculator.calculate(skill), toModificationDtos(skill.getModifications()));
    }

    private ClassDTO toClassDto(Class characterClass) {
        ClassDTO dto = new ClassDTO();
        dto.setId(characterClass.getId());
        CharacterClass linked = characterClass.getLinkedClass();
        dto.setClassId(linked == null ? null : linked.getId());
        dto.setClassName(characterClass.displayName());
        dto.setHitDie(linked == null ? null : linked.getHitDie());
        dto.setLevel(characterClass.getLevel());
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
