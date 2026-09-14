package org.wolvitor.CharacterSheet.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.ClassDefinition;
import org.wolvitor.CharacterSheet.entities.DefenseEntry;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.Modifications.entities.CharacterValueModification;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.AlignmentEnum;
import org.wolvitor.enums.CharacterSheetView;
import org.wolvitor.enums.DefenseTypes;
import org.wolvitor.enums.Defendables;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.ModificationOrigin;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.SizeEnum;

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
    private ClassDefinitionRepository classDefinitionRepository;

    @Test
    void savesAndReloadsACharacterWithItsFullGraph() {
        SkillDefinition stealthDefinition = skillDefinitionRepository.save(
                new SkillDefinition(null, "Stealth", Ability.DEX, Set.of(CharacterSheetView.COMBAT)));
        ClassDefinition clericDefinition = classDefinitionRepository.save(
                new ClassDefinition(null, "Cleric", List.of(Ability.WIS), Die.D8));

        Character character = new Character();
        character.setCampaignId(1L);
        character.setOwnerId(5L);
        character.setName("Gordon Tumbleweed");
        character.setSize(SizeEnum.SMALL);
        character.setAlignment(AlignmentEnum.LAWFUL_NEUTRAL);
        character.getDefenses().add(new DefenseEntry(DefenseTypes.IMMUNITY, Defendables.FRIGHTENED));

        CharacterSkill stealth = new CharacterSkill();
        stealth.setCharacter(character);
        stealth.setSkillDefinition(stealthDefinition);
        stealth.setModifier(-2);
        stealth.setProficiency(ProficencyLevel.NONE);
        character.getSkills().add(stealth);

        Class clericClass = new Class();
        clericClass.setCharacter(character);
        clericClass.setClassDefinition(clericDefinition);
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
        assertThat(reloaded.getClasses()).hasSize(1);
        assertThat(reloaded.getClasses().get(0).getSpellcasting()).hasSize(1);
        assertThat(reloaded.getClasses().get(0).getSpellcasting().get(0).getSpellSaveDC()).isEqualTo(16);
        assertThat(reloaded.getTenacity()).isEqualTo(10);
        assertThat(reloaded.getStrain()).isEqualTo(0);
        assertThat(reloaded.getConditions()).isEmpty();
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
}
