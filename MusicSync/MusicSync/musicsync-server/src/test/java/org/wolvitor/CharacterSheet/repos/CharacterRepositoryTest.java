package org.wolvitor.CharacterSheet.repos;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.CharacterSheet.entities.DefenseEntry;
import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.Modifications.entities.CharacterValueModification;
import org.wolvitor.Modifications.entities.SavingThrowModification;
import org.wolvitor.Modifications.entities.SkillModification;
import org.wolvitor.Modifications.entities.SpeedModification;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.AlignmentEnum;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.CharacterSheetView;
import org.wolvitor.enums.DefenseTypes;
import org.wolvitor.enums.Defendables;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.ModificationOrigin;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SizeEnum;
import org.wolvitor.enums.SpeedType;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class CharacterRepositoryTest {

    @Autowired
    private CharacterRepository characterRepository;

    @Autowired
    private SkillDefinitionRepository skillDefinitionRepository;

    @Autowired
    private CharacterClassRepository characterClassRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void savesAndReloadsACharacterWithItsFullGraph() {
        SkillDefinition stealthDefinition = skillDefinitionRepository.save(
                new SkillDefinition(null, "Stealth", Ability.DEX, Set.of(CharacterSheetView.COMBAT)));
        CharacterClass cleric = new CharacterClass(null, null, "Cleric", new ArrayList<>());
        cleric.setSourceKey("cleric");
        cleric.setHitDie(Die.D8);
        cleric.setCasterProgression(CasterProgression.FULL);
        cleric.getMainAbilities().add(Ability.WIS);
        CharacterClass clericGlobal = characterClassRepository.save(cleric);

        Character character = new Character();
        character.setCampaignId(1L);
        character.setOwnerId(5L);
        character.setName("Gordon Tumbleweed");
        character.setSize(SizeEnum.SMALL);
        character.setAlignment(AlignmentEnum.LAWFUL_NEUTRAL);
        character.getDefenses().add(new DefenseEntry(DefenseTypes.IMMUNITY, Defendables.FRIGHTENED));
        character.setArmorProficiencies(Set.of(ArmorProficiency.LIGHT_ARMOR));
        character.setWeaponProficiencies(Set.of(WeaponProficiency.SHORTSWORD, WeaponProficiency.CROSSBOW_LIGHT));
        character.setToolProficiencies(Set.of(ToolProficiency.THIEVES_TOOLS));
        character.setLanguages(Set.of(Language.COMMON, Language.UNDERCOMMON));

        CharacterSkill stealth = new CharacterSkill();
        stealth.setCharacter(character);
        stealth.setSkillDefinition(stealthDefinition);
        stealth.setGoverningAbility(Ability.DEX);
        stealth.setProficiency(ProficencyLevel.NONE);
        SkillModification stealthBonus = new SkillModification();
        stealthBonus.setCharacterSkill(stealth);
        stealthBonus.setType(ModificationType.BONUS);
        stealthBonus.setValue(-2);
        stealthBonus.setLabel("Heavy armor penalty");
        stealth.getModifications().add(stealthBonus);
        character.getSkills().add(stealth);

        Class clericClass = new Class();
        clericClass.setCharacter(character);
        clericClass.setLinkedClass(clericGlobal);
        clericClass.setLevel(5);
        SpellClass spellClass = new SpellClass();
        spellClass.setCharacterClass(clericClass);
        spellClass.setName("Cleric");
        spellClass.setSpellcastingAbility(Ability.WIS);
        spellClass.setSpellSaveDC(16);
        spellClass.setSpellAttackBonus(8);
        clericClass.getSpellcasting().add(spellClass);
        character.getClasses().add(clericClass);

        Character saved = characterRepository.save(character);
        characterRepository.flush();

        Character reloaded = characterRepository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getName()).isEqualTo("Gordon Tumbleweed");
        assertThat(reloaded.getDefenses()).hasSize(1);
        assertThat(reloaded.getDefenses().get(0).getDefendable()).isEqualTo(Defendables.FRIGHTENED);
        assertThat(reloaded.getSkills()).hasSize(1);
        CharacterSkill reloadedStealth = reloaded.getSkills().iterator().next();
        assertThat(reloadedStealth.getGoverningAbility()).isEqualTo(Ability.DEX);
        assertThat(reloadedStealth.getModifications()).hasSize(1);
        assertThat(reloadedStealth.getModifications().get(0).getLabel()).isEqualTo("Heavy armor penalty");
        assertThat(reloaded.getClasses()).hasSize(1);
        assertThat(reloaded.getClasses().get(0).getSpellcasting()).hasSize(1);
        assertThat(reloaded.getClasses().get(0).getSpellcasting().get(0).getSpellSaveDC()).isEqualTo(16);
        assertThat(reloaded.getTenacity()).isEqualTo(10);
        assertThat(reloaded.getStrain()).isEqualTo(0);
        assertThat(reloaded.getConditions()).isEmpty();
        assertThat(reloaded.getArmorProficiencies()).containsExactly(ArmorProficiency.LIGHT_ARMOR);
        assertThat(reloaded.getWeaponProficiencies())
                .containsExactlyInAnyOrder(WeaponProficiency.SHORTSWORD, WeaponProficiency.CROSSBOW_LIGHT);
        assertThat(reloaded.getToolProficiencies()).containsExactly(ToolProficiency.THIEVES_TOOLS);
        assertThat(reloaded.getLanguages()).containsExactlyInAnyOrder(Language.COMMON, Language.UNDERCOMMON);
    }

    @Test
    void savesAndReloadsCharacterValueModifications() {
        Character character = new Character();
        character.setCampaignId(1L);
        character.setOwnerId(5L);
        character.setStrength(14);

        CharacterValueModification bullsStrength = new CharacterValueModification();
        bullsStrength.setCharacter(character);
        bullsStrength.setSlot(AdjustableValue.STRENGTH);
        bullsStrength.setType(ModificationType.BONUS);
        bullsStrength.setOrigin(ModificationOrigin.MANUAL);
        bullsStrength.setValue(2);
        bullsStrength.setLabel("Bull's Strength");
        character.getValueModifications().add(bullsStrength);

        Character saved = characterRepository.save(character);
        characterRepository.flush();

        Character reloaded = characterRepository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getValueModifications()).hasSize(1);
        CharacterValueModification reloadedModification = reloaded.getValueModifications().get(0);
        assertThat(reloadedModification.getSlot()).isEqualTo(AdjustableValue.STRENGTH);
        assertThat(reloadedModification.getType()).isEqualTo(ModificationType.BONUS);
        assertThat(reloadedModification.getValue()).isEqualTo(2);
        assertThat(reloadedModification.getLabel()).isEqualTo("Bull's Strength");
    }

    @Test
    void savesAndReloadsSpeedsAndSensesWithTheirModifications() {
        Character character = new Character();
        character.setCampaignId(1L);
        character.setOwnerId(5L);

        SpeedEntry walking = new SpeedEntry();
        walking.setCharacter(character);
        walking.setType(SpeedType.WALKING);
        walking.setBaseValue(30);
        SpeedModification walkingBonus = new SpeedModification();
        walkingBonus.setSpeedEntry(walking);
        walkingBonus.setType(ModificationType.BONUS);
        walkingBonus.setValue(10);
        walkingBonus.setLabel("Longstrider");
        walking.getModifications().add(walkingBonus);
        character.getSpeeds().add(walking);

        SenseEntry darkvision = new SenseEntry();
        darkvision.setCharacter(character);
        darkvision.setType(SenseType.DARKVISION);
        darkvision.setBaseValue(60);
        character.getSenses().add(darkvision);

        Character saved = characterRepository.save(character);
        characterRepository.flush();
        entityManager.clear();

        Character reloaded = characterRepository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getSpeeds()).hasSize(1);
        SpeedEntry reloadedWalking = reloaded.getSpeeds().get(0);
        assertThat(reloadedWalking.getType()).isEqualTo(SpeedType.WALKING);
        assertThat(reloadedWalking.getBaseValue()).isEqualTo(30);
        assertThat(reloadedWalking.getModifications()).hasSize(1);
        assertThat(reloadedWalking.getModifications().get(0).getLabel()).isEqualTo("Longstrider");

        assertThat(reloaded.getSenses()).hasSize(1);
        assertThat(reloaded.getSenses().get(0).getType()).isEqualTo(SenseType.DARKVISION);
        assertThat(reloaded.getSenses().get(0).getBaseValue()).isEqualTo(60);
    }

    @Test
    void savesAndReloadsSavingThrowModifications() {
        Character character = new Character();
        character.setCampaignId(1L);
        character.setOwnerId(5L);
        character.setSavingThrowWisdom(4);
        character.setSavingThrowWisdomProficient(true);

        SavingThrowModification resistance = new SavingThrowModification();
        resistance.setCharacter(character);
        resistance.setAbility(Ability.WIS);
        resistance.setType(ModificationType.BONUS);
        resistance.setValue(2);
        resistance.setLabel("Cloak of Protection");
        character.getSavingThrowModifications().add(resistance);

        Character saved = characterRepository.save(character);
        characterRepository.flush();
        entityManager.clear();

        Character reloaded = characterRepository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getSavingThrowModifications()).hasSize(1);
        SavingThrowModification reloadedModification = reloaded.getSavingThrowModifications().get(0);
        assertThat(reloadedModification.getAbility()).isEqualTo(Ability.WIS);
        assertThat(reloadedModification.getValue()).isEqualTo(2);
        assertThat(reloadedModification.getLabel()).isEqualTo("Cloak of Protection");
    }

    @Test
    void findByCampaignIdAndOwnerIdReturnsOnlyThatPlayersCharactersInThatCampaign() {
        Character ownersCharacterInCampaign1 = new Character();
        ownersCharacterInCampaign1.setCampaignId(1L);
        ownersCharacterInCampaign1.setOwnerId(5L);
        ownersCharacterInCampaign1.setName("Gordon Tumbleweed");
        characterRepository.save(ownersCharacterInCampaign1);

        Character sameOwnerSecondCharacterInCampaign1 = new Character();
        sameOwnerSecondCharacterInCampaign1.setCampaignId(1L);
        sameOwnerSecondCharacterInCampaign1.setOwnerId(5L);
        sameOwnerSecondCharacterInCampaign1.setName("Ivy");
        characterRepository.save(sameOwnerSecondCharacterInCampaign1);

        Character sameOwnerButDifferentCampaign = new Character();
        sameOwnerButDifferentCampaign.setCampaignId(2L);
        sameOwnerButDifferentCampaign.setOwnerId(5L);
        sameOwnerButDifferentCampaign.setName("Other Campaign Character");
        characterRepository.save(sameOwnerButDifferentCampaign);

        Character differentOwnerSameCampaign = new Character();
        differentOwnerSameCampaign.setCampaignId(1L);
        differentOwnerSameCampaign.setOwnerId(9L);
        differentOwnerSameCampaign.setName("Someone Else's Character");
        characterRepository.save(differentOwnerSameCampaign);

        List<Character> found = characterRepository.findByCampaignIdAndOwnerId(1L, 5L);

        assertThat(found).extracting(Character::getName)
                .containsExactlyInAnyOrder("Gordon Tumbleweed", "Ivy");
    }

    @Test
    void findByCampaignIdAndOwnerIdReturnsEmptyListWhenNoneMatch() {
        List<Character> found = characterRepository.findByCampaignIdAndOwnerId(1L, 5L);

        assertThat(found).isEmpty();
    }
}
