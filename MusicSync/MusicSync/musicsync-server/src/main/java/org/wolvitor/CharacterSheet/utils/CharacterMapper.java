package org.wolvitor.CharacterSheet.utils;

import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.dtos.CharacterSheet.CharacterDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterSkillDTO;
import org.wolvitor.dtos.CharacterSheet.ClassDTO;
import org.wolvitor.dtos.CharacterSheet.DefenseEntryDTO;
import org.wolvitor.dtos.CharacterSheet.SpellClassDTO;

public class CharacterMapper {

    private CharacterMapper() {
    }

    public static CharacterDTO toDto(Character entity) {
        if (entity == null) {
            return null;
        }
        CharacterDTO dto = new CharacterDTO();
        dto.setId(entity.getId());
        dto.setCampaignId(entity.getCampaignId());
        dto.setOwnerId(entity.getOwnerId());

        dto.setName(entity.getName());
        dto.setSpecies(entity.getSpecies());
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

        dto.setStrength(entity.getStrength());
        dto.setDexterity(entity.getDexterity());
        dto.setConstitution(entity.getConstitution());
        dto.setIntelligence(entity.getIntelligence());
        dto.setWisdom(entity.getWisdom());
        dto.setCharisma(entity.getCharisma());

        dto.setSavingThrowStrength(entity.getSavingThrowStrength());
        dto.setSavingThrowDexterity(entity.getSavingThrowDexterity());
        dto.setSavingThrowConstitution(entity.getSavingThrowConstitution());
        dto.setSavingThrowIntelligence(entity.getSavingThrowIntelligence());
        dto.setSavingThrowWisdom(entity.getSavingThrowWisdom());
        dto.setSavingThrowCharisma(entity.getSavingThrowCharisma());
        dto.setSavingThrowStrengthProficient(entity.isSavingThrowStrengthProficient());
        dto.setSavingThrowDexterityProficient(entity.isSavingThrowDexterityProficient());
        dto.setSavingThrowConstitutionProficient(entity.isSavingThrowConstitutionProficient());
        dto.setSavingThrowIntelligenceProficient(entity.isSavingThrowIntelligenceProficient());
        dto.setSavingThrowWisdomProficient(entity.isSavingThrowWisdomProficient());
        dto.setSavingThrowCharismaProficient(entity.isSavingThrowCharismaProficient());
        dto.setSavingThrowModifiers(entity.getSavingThrowModifiers());
        dto.setProficiencyBonus(entity.getProficiencyBonus());

        dto.setSkills(entity.getSkills().stream().map(CharacterMapper::toSkillDto).toList());
        dto.setClasses(entity.getClasses().stream().map(CharacterMapper::toClassDto).toList());

        dto.setMaxHp(entity.getMaxHp());
        dto.setCurrentHp(entity.getCurrentHp());
        dto.setTempHp(entity.getTempHp());
        dto.setInitiative(entity.getInitiative());
        dto.setArmorClass(entity.getArmorClass());
        dto.setDefenses(entity.getDefenses().stream()
                .map(d -> new DefenseEntryDTO(d.getDefenseType(), d.getDefendable()))
                .toList());

        dto.setWalkingSpeed(entity.getWalkingSpeed());
        dto.setClimbingSpeed(entity.getClimbingSpeed());
        dto.setSwimmingSpeed(entity.getSwimmingSpeed());
        dto.setFlyingSpeed(entity.getFlyingSpeed());
        dto.setBurrowingSpeed(entity.getBurrowingSpeed());

        dto.setDarkvision(entity.getDarkvision());
        dto.setTruesight(entity.getTruesight());
        dto.setTremorsense(entity.getTremorsense());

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

        dto.setManualReview(entity.isManualReview());
        dto.setManualReviewReason(entity.getManualReviewReason());

        return dto;
    }

    private static CharacterSkillDTO toSkillDto(CharacterSkill skill) {
        CharacterSkillDTO dto = new CharacterSkillDTO();
        dto.setId(skill.getId());
        dto.setSkillDefinitionId(skill.getSkillDefinition().getId());
        dto.setSkillName(skill.getSkillDefinition().getName());
        dto.setMainAbility(skill.getSkillDefinition().getMainAbility());
        dto.setModifier(skill.getModifier());
        dto.setProficiency(skill.getProficiency());
        dto.setDisadvantage(skill.isDisadvantage());
        return dto;
    }

    private static ClassDTO toClassDto(Class characterClass) {
        ClassDTO dto = new ClassDTO();
        dto.setId(characterClass.getId());
        if (characterClass.getClassDefinition() != null) {
            dto.setClassDefinitionId(characterClass.getClassDefinition().getId());
            dto.setClassName(characterClass.getClassDefinition().getName());
            dto.setHitDie(characterClass.getClassDefinition().getHitDie());
        }
        dto.setLevel(characterClass.getLevel());
        dto.setSpellcasting(characterClass.getSpellcasting().stream().map(CharacterMapper::toSpellClassDto).toList());
        return dto;
    }

    private static SpellClassDTO toSpellClassDto(SpellClass spellClass) {
        SpellClassDTO dto = new SpellClassDTO();
        dto.setId(spellClass.getId());
        dto.setName(spellClass.getName());
        dto.setSpellcastingAbility(spellClass.getSpellcastingAbility());
        dto.setSpellSaveDC(spellClass.getSpellSaveDC());
        dto.setSpellAttackBonus(spellClass.getSpellAttackBonus());
        return dto;
    }
}
