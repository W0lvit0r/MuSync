package org.wolvitor.CharacterSheet.utils;

import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;
import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.CharacterSheet.entities.DefenseEntry;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.Modifications.entities.CharacterValueModification;
import org.wolvitor.Modifications.entities.SavingThrowModification;
import org.wolvitor.Modifications.entities.SkillModification;
import org.wolvitor.Modifications.entities.SpeedModification;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.dtos.CharacterSheet.CharacterDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterFeatDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterFeatPickDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterSkillDTO;
import org.wolvitor.dtos.CharacterSheet.ClassDTO;
import org.wolvitor.dtos.CharacterSheet.ModificationDTO;
import org.wolvitor.enums.ModificationOrigin;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ValueSource;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.AlignmentEnum;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.CharacterSheetView;
import org.wolvitor.enums.CreatureType;
import org.wolvitor.enums.DefenseTypes;
import org.wolvitor.enums.Defendables;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.FeatPickValueType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SizeEnum;
import org.wolvitor.enums.SpeedType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class CharacterDtoAssemblerTest {

    private final CharacterDtoAssembler assembler = new CharacterDtoAssembler(new SheetCalculator());

    @Test
    void toDtoOfNullReturnsNull() {
        assertThat(assembler.toDto(null)).isNull();
    }

    @Test
    void mapsAFullyPopulatedCharacterToItsDto() {
        Character character = new Character();

        // --- Identity ---
        character.setId(1L);
        character.setCampaignId(2L);
        character.setOwnerId(3L);
        character.setName("Gordon Tumbleweed");
        character.setSpecies("Lightfoot Halfling");
        character.setBackground("Sailor");
        character.setGender("Male");
        character.setAge("34");
        character.setSize(SizeEnum.SMALL);
        character.setHeight("3'4\"");
        character.setWeight("42 lb.");
        character.setAlignment(AlignmentEnum.CHAOTIC_GOOD);
        character.setFaith("None");
        character.setSkin("Tan");
        character.setEyes("Brown");
        character.setHair("Black");

        // --- Abilities ---
        character.setStrength(10);
        character.setDexterity(18);
        character.setConstitution(14);
        character.setIntelligence(12);
        character.setWisdom(16);
        character.setCharisma(8);

        // --- Saving throws ---
        character.setSavingThrowStrengthProficient(false);
        character.setSavingThrowDexterityProficient(true);
        character.setSavingThrowConstitutionProficient(false);
        character.setSavingThrowIntelligenceProficient(false);
        character.setSavingThrowWisdomProficient(true);
        character.setSavingThrowCharismaProficient(false);
        character.setProficiencyBonus(3);

        // --- Battle ---
        character.setMaxHp(83);
        character.setCurrentHp(50);
        character.setTempHp(5);
        character.setInitiative(4);
        character.setArmorClass(19);

        // --- Passives (order matters -- a swapped passiveInsight/
        // passiveInvestigation was specifically named as a risk) ---
        character.setPassivePerception(23);
        character.setPassiveInsight(18);
        character.setPassiveInvestigation(16);

        character.setManualReview(true);
        character.setManualReviewReason("Spellcasting header fields have mismatched token counts");

        // --- Proficiencies / inventory strings ---
        character.setArmorProficiencies(Set.of(ArmorProficiency.LIGHT_ARMOR, ArmorProficiency.MEDIUM_ARMOR));
        character.setWeaponProficiencies(Set.of(WeaponProficiency.SIMPLE_WEAPONS, WeaponProficiency.MARTIAL_WEAPONS));
        character.setToolProficiencies(Set.of(ToolProficiency.THIEVES_TOOLS));
        character.setLanguages(Set.of(Language.COMMON, Language.HALFLING));
        character.setCopper(10);
        character.setSilver(20);
        character.setGold(150);
        character.setElectrum(0);
        character.setPlatinum(2);
        character.setCarriedWeight(80);
        character.setItems("Bag of Holding");
        character.setAttunedItems("Molaesmyrian Weave Engine");

        // --- Skill ---
        SkillDefinition skillDefinition = new SkillDefinition(101L, "Stealth", Ability.DEX, Set.of(CharacterSheetView.COMBAT));
        CharacterSkill skill = new CharacterSkill();
        skill.setId(201L);
        skill.setCharacter(character);
        skill.setSkillDefinition(skillDefinition);
        skill.setGoverningAbility(Ability.DEX);
        skill.setProficiency(ProficencyLevel.EXPERTISE);
        skill.setDisadvantage(true);
        character.getSkills().add(skill);

        // --- Classes: one linked to a global class, one unlinked homebrew ---
        CharacterClass rogueGlobal = new CharacterClass(301L, null, "Rogue", new ArrayList<>());
        rogueGlobal.setSourceKey("rogue");
        rogueGlobal.setHitDie(Die.D8);
        rogueGlobal.setCasterProgression(CasterProgression.NONE);
        rogueGlobal.getMainAbilities().add(Ability.DEX);
        Class rogueClass = new Class();
        rogueClass.setId(401L);
        rogueClass.setCharacter(character);
        rogueClass.setLinkedClass(rogueGlobal);
        // Stored parsed name deliberately differs from the linked class's
        // name, to prove the linked class wins when both are present (D4).
        rogueClass.setName("Rogueish Scoundrel");
        rogueClass.setLevel(5);
        rogueClass.setFirstClass(true);

        SpellClass spellClass = new SpellClass();
        spellClass.setId(501L);
        spellClass.setCharacterClass(rogueClass);
        spellClass.setName("Rogue");
        spellClass.setSpellcastingAbility(Ability.INT);
        spellClass.setSpellSaveDC(13);
        spellClass.setSpellAttackBonus(5);
        rogueClass.getSpellcasting().add(spellClass);

        Class homebrewClass = new Class();
        homebrewClass.setId(402L);
        homebrewClass.setCharacter(character);
        homebrewClass.setLinkedClass(null);
        // No class matched at import, but the parsed name was kept
        // (Task 1/BE-3) -- toClassDto should fall back to it.
        homebrewClass.setName("Blade Singer");
        homebrewClass.setLevel(3);

        character.getClasses().add(rogueClass);
        character.getClasses().add(homebrewClass);

        // --- Defense entry ---
        character.getDefenses().add(new DefenseEntry(DefenseTypes.RESISTANCE, Defendables.FIRE));

        CharacterDTO dto = assembler.toDto(character);

        assertThat(dto).isNotNull();

        // Representative scalar sample
        assertThat(dto.getId()).isEqualTo(1L);
        assertThat(dto.getCampaignId()).isEqualTo(2L);
        assertThat(dto.getOwnerId()).isEqualTo(3L);
        assertThat(dto.getName()).isEqualTo("Gordon Tumbleweed");
        assertThat(dto.getSpecies()).isEqualTo("Lightfoot Halfling");
        assertThat(dto.getSize()).isEqualTo(SizeEnum.SMALL);
        assertThat(dto.getAlignment()).isEqualTo(AlignmentEnum.CHAOTIC_GOOD);

        assertThat(dto.getStrength().getValue()).isEqualTo(10);
        assertThat(dto.getStrength().getModifications()).isEmpty();
        assertThat(dto.getDexterity().getValue()).isEqualTo(18);
        assertThat(dto.getConstitution().getValue()).isEqualTo(14);
        assertThat(dto.getIntelligence().getValue()).isEqualTo(12);
        assertThat(dto.getWisdom().getValue()).isEqualTo(16);
        assertThat(dto.getCharisma().getValue()).isEqualTo(8);

        assertThat(dto.isSavingThrowDexterityProficient()).isTrue();
        assertThat(dto.isSavingThrowWisdomProficient()).isTrue();
        assertThat(dto.isSavingThrowStrengthProficient()).isFalse();
        // Total level 8 -> PB 3.
        assertThat(dto.getProficiencyBonus().getValue()).isEqualTo(3);
        // Saves derive from the scores: STR 10 -> 0; DEX 18 -> +4, proficient -> 4 + PB 3 = 7.
        assertThat(dto.getSavingThrowStrength().getValue()).isEqualTo(0);
        assertThat(dto.getSavingThrowDexterity().getValue()).isEqualTo(7);

        // D7: rogue d8 x5 (8 + 4*5) + homebrew (unlinked, no die) + CON +2 x 8 levels = 28 + 16.
        assertThat(dto.getMaxHp().getValue()).isEqualTo(44);
        assertThat(dto.getCurrentHp()).isEqualTo(50);
        assertThat(dto.getTempHp()).isEqualTo(5);
        // Unarmored: initiative = DEX mod 4; AC = 10 + DEX mod.
        assertThat(dto.getInitiative().getValue()).isEqualTo(4);
        assertThat(dto.getArmorClass().getValue()).isEqualTo(14);

        // Passives, in order -- guards against a passiveInsight/passiveInvestigation
        // transposition. WIS 16 (+3), INT 12 (+1); the only skill row is Stealth, so
        // all three fall back to 10 + the ability modifier.
        assertThat(dto.getPassivePerception().getValue()).isEqualTo(13);
        assertThat(dto.getPassiveInsight().getValue()).isEqualTo(13);
        assertThat(dto.getPassiveInvestigation().getValue()).isEqualTo(11);

        // Small, STR 10: 15 x 10 halved by nothing (Small counts as Medium) = 150 / 300.
        assertThat(dto.getCarryingCapacity()).isEqualTo(150);
        assertThat(dto.getPushDragLift()).isEqualTo(300);
        assertThat(dto.getCarriedWeight()).isEqualTo(80);

        assertThat(dto.getArmorProficiencies())
                .containsExactlyInAnyOrder(ArmorProficiency.LIGHT_ARMOR, ArmorProficiency.MEDIUM_ARMOR);
        assertThat(dto.getWeaponProficiencies())
                .containsExactlyInAnyOrder(WeaponProficiency.SIMPLE_WEAPONS, WeaponProficiency.MARTIAL_WEAPONS);
        assertThat(dto.getToolProficiencies()).containsExactly(ToolProficiency.THIEVES_TOOLS);
        assertThat(dto.getLanguages()).containsExactlyInAnyOrder(Language.COMMON, Language.HALFLING);
        assertThat(dto.getItems()).isEqualTo("Bag of Holding");
        assertThat(dto.getAttunedItems()).isEqualTo("Molaesmyrian Weave Engine");

        assertThat(dto.isManualReview()).isTrue();
        assertThat(dto.getManualReviewReason()).isEqualTo("Spellcasting header fields have mismatched token counts");

        // --- Skill ---
        assertThat(dto.getSkills()).hasSize(1);
        assertThat(dto.getSkills().get(0).getSkillDefinitionId()).isEqualTo(101L);
        assertThat(dto.getSkills().get(0).getSkillName()).isEqualTo("Stealth");
        assertThat(dto.getSkills().get(0).getMainAbility()).isEqualTo(Ability.DEX);
        assertThat(dto.getSkills().get(0).getViews()).containsExactly(CharacterSheetView.COMBAT);
        assertThat(dto.getSkills().get(0).getProficiency()).isEqualTo(ProficencyLevel.EXPERTISE);
        assertThat(dto.getSkills().get(0).isDisadvantage()).isTrue();
        assertThat(dto.getSkills().get(0).getGoverningAbility()).isEqualTo(Ability.DEX);
        // DEX 18 -> +4 modifier, EXPERTISE at profBonus 3 -> +6 scaled bonus.
        assertThat(dto.getSkills().get(0).getModifier().getValue()).isEqualTo(10);
        assertThat(dto.getSkills().get(0).getModifier().getModifications()).isEmpty();

        // --- Classes ---
        assertThat(dto.getClasses()).hasSize(2);
        ClassDTO rogueDto = dto.getClasses().stream()
                .filter(c -> Long.valueOf(401L).equals(c.getId())).findFirst().orElseThrow();
        assertThat(rogueDto.getClassId()).isEqualTo(301L);
        assertThat(rogueDto.getClassName()).isEqualTo("Rogue");
        assertThat(rogueDto.getHitDie()).isEqualTo(Die.D8);
        assertThat(rogueDto.getLevel()).isEqualTo(5);
        assertThat(rogueDto.isFirstClass()).isTrue();
        assertThat(rogueDto.getSpellcasting()).hasSize(1);
        assertThat(rogueDto.getSpellcasting().get(0).getName()).isEqualTo("Rogue");
        assertThat(rogueDto.getSpellcasting().get(0).getSpellcastingAbility()).isEqualTo(Ability.INT);
        assertThat(rogueDto.getSpellcasting().get(0).getSpellSaveDC()).isEqualTo(13);
        assertThat(rogueDto.getSpellcasting().get(0).getSpellAttackBonus()).isEqualTo(5);

        ClassDTO homebrewDto = dto.getClasses().stream()
                .filter(c -> Long.valueOf(402L).equals(c.getId())).findFirst().orElseThrow();
        assertThat(homebrewDto.getClassId()).isNull();
        // Falls back to the entry's stored parsed name when there's no
        // linked class to take the canonical spelling from.
        assertThat(homebrewDto.getClassName()).isEqualTo("Blade Singer");
        assertThat(homebrewDto.getHitDie()).isNull();
        assertThat(homebrewDto.getLevel()).isEqualTo(3);
        assertThat(homebrewDto.isFirstClass()).isFalse();
        assertThat(homebrewDto.getSpellcasting()).isEmpty();

        // --- Defenses ---
        assertThat(dto.getDefenses()).hasSize(1);
        assertThat(dto.getDefenses().get(0).getDefenseType()).isEqualTo(DefenseTypes.RESISTANCE);
        assertThat(dto.getDefenses().get(0).getDefendable()).isEqualTo(Defendables.FIRE);
    }

    @Test
    void appliesAModificationOnTopOfAnAbilityScore() {
        Character character = new Character();
        character.setStrength(14);
        character.setDexterity(12);
        CharacterValueModification bonus = new CharacterValueModification();
        bonus.setCharacter(character);
        bonus.setSlot(AdjustableValue.STRENGTH);
        bonus.setType(ModificationType.BONUS);
        bonus.setValue(2);
        bonus.setLabel("Gauntlets of Ogre Power");
        character.getValueModifications().add(bonus);

        CharacterDTO dto = assembler.toDto(character);

        assertThat(dto.getStrength().getValue()).isEqualTo(16);
        assertThat(dto.getStrength().getModifications()).hasSize(1);
        assertThat(dto.getStrength().getModifications().get(0).getLabel()).isEqualTo("Gauntlets of Ogre Power");
        assertThat(dto.getStrength().getModifications().get(0).getType()).isEqualTo(ModificationType.BONUS);
        assertThat(dto.getStrength().getModifications().get(0).getValue()).isEqualTo(2);
        assertThat(dto.getDexterity().getModifications()).isEmpty();
    }

    @Test
    void anUnimportedAbilityScoreIsNullNotZero() {
        Character character = new Character();

        CharacterDTO dto = assembler.toDto(character);

        assertThat(dto.getStrength()).isNull();
        assertThat(dto.getArmorClass()).isNull();
        assertThat(dto.getInitiative()).isNull();
    }

    @Test
    void mapsTheLinkedSpecies() {
        Character entity = new Character();
        Species species = new Species(4L, 7L, null, "Lightfoot (Nox)");
        species.setCreatureType(CreatureType.HUMANOID);
        entity.setLinkedSpecies(species);
        entity.setSpeciesSpellcastingAbility(Ability.CHA);

        CharacterDTO dto = assembler.toDto(entity);

        assertThat(dto.getSpeciesId()).isEqualTo(4L);
        assertThat(dto.getLinkedSpeciesName()).isEqualTo("Lightfoot (Nox)");
        assertThat(dto.getCreatureType()).isEqualTo(CreatureType.HUMANOID);
        assertThat(dto.getSpeciesSpellcastingAbility()).isEqualTo(Ability.CHA);
    }

    @Test
    void anUnlinkedCharacterHasNoSpeciesFields() {
        CharacterDTO dto = assembler.toDto(new Character());

        assertThat(dto.getSpeciesId()).isNull();
        assertThat(dto.getCreatureType()).isNull();
    }

    @Test
    void appliesAModificationOnTopOfASavingThrow() {
        Character character = new Character();
        character.setWisdom(12);
        character.setStrength(10);
        SavingThrowModification bonus = new SavingThrowModification();
        bonus.setCharacter(character);
        bonus.setAbility(Ability.WIS);
        bonus.setType(ModificationType.BONUS);
        bonus.setValue(2);
        bonus.setLabel("Cloak of Protection");
        character.getSavingThrowModifications().add(bonus);

        CharacterDTO dto = assembler.toDto(character);

        assertThat(dto.getSavingThrowWisdom().getValue()).isEqualTo(3); // +1 from WIS 12, +2 bonus
        assertThat(dto.getSavingThrowWisdom().getModifications()).hasSize(1);
        assertThat(dto.getSavingThrowWisdom().getModifications().get(0).getLabel()).isEqualTo("Cloak of Protection");
        assertThat(dto.getSavingThrowStrength().getModifications()).isEmpty();
    }

    @Test
    void anUnimportedSavingThrowIsNullNotZero() {
        Character character = new Character();

        CharacterDTO dto = assembler.toDto(character);

        assertThat(dto.getSavingThrowWisdom()).isNull();
    }

    @Test
    void mapsSpeedsAndSensesWithTheirModifications() {
        Character character = new Character();

        SpeedEntry walking = new SpeedEntry();
        walking.setCharacter(character);
        walking.setType(SpeedType.WALKING);
        walking.setBaseValue(30);
        SpeedModification longstrider = new SpeedModification();
        longstrider.setSpeedEntry(walking);
        longstrider.setType(ModificationType.BONUS);
        longstrider.setValue(10);
        longstrider.setLabel("Longstrider");
        walking.getModifications().add(longstrider);
        character.getSpeeds().add(walking);

        SenseEntry darkvision = new SenseEntry();
        darkvision.setCharacter(character);
        darkvision.setType(SenseType.DARKVISION);
        darkvision.setBaseValue(60);
        character.getSenses().add(darkvision);

        CharacterDTO dto = assembler.toDto(character);

        assertThat(dto.getSpeeds()).hasSize(1);
        assertThat(dto.getSpeeds().get(0).getType()).isEqualTo(SpeedType.WALKING);
        assertThat(dto.getSpeeds().get(0).getValue()).isEqualTo(40);
        assertThat(dto.getSpeeds().get(0).getModifications()).hasSize(1);
        assertThat(dto.getSpeeds().get(0).getModifications().get(0).getLabel()).isEqualTo("Longstrider");

        assertThat(dto.getSenses()).hasSize(1);
        assertThat(dto.getSenses().get(0).getType()).isEqualTo(SenseType.DARKVISION);
        assertThat(dto.getSenses().get(0).getValue()).isEqualTo(60);
        assertThat(dto.getSenses().get(0).getModifications()).isEmpty();
    }

    @Test
    void anEmptySpeedsAndSensesListStaysEmptyNotNull() {
        Character character = new Character();

        CharacterDTO dto = assembler.toDto(character);

        assertThat(dto.getSpeeds()).isEmpty();
        assertThat(dto.getSenses()).isEmpty();
    }

    @Test
    void appliesAModificationOnTopOfASkillModifier() {
        Character character = new Character();
        character.setDexterity(10);
        character.setProficiencyBonus(2);
        SkillDefinition skillDefinition = new SkillDefinition(101L, "Stealth", Ability.DEX, Set.of());
        CharacterSkill skill = new CharacterSkill();
        skill.setCharacter(character);
        skill.setSkillDefinition(skillDefinition);
        skill.setGoverningAbility(Ability.DEX);
        skill.setProficiency(ProficencyLevel.NONE);
        SkillModification bonus = new SkillModification();
        bonus.setCharacterSkill(skill);
        bonus.setType(ModificationType.BONUS);
        bonus.setValue(3);
        bonus.setLabel("Boots of Elvenkind");
        skill.getModifications().add(bonus);
        character.getSkills().add(skill);

        CharacterDTO dto = assembler.toDto(character);

        CharacterSkillDTO stealthDto = dto.getSkills().get(0);
        assertThat(stealthDto.getModifier().getValue()).isEqualTo(3);
        assertThat(stealthDto.getModifier().getModifications()).hasSize(1);
        assertThat(stealthDto.getModifier().getModifications().get(0).getLabel()).isEqualTo("Boots of Elvenkind");
    }

    @Test
    void anUnimportedGoverningAbilityScoreMakesTheModifierNullNotZero() {
        Character character = new Character();
        SkillDefinition skillDefinition = new SkillDefinition(101L, "Stealth", Ability.DEX, Set.of());
        CharacterSkill skill = new CharacterSkill();
        skill.setCharacter(character);
        skill.setSkillDefinition(skillDefinition);
        skill.setGoverningAbility(Ability.DEX);
        skill.setProficiency(ProficencyLevel.NONE);
        character.getSkills().add(skill);

        CharacterDTO dto = assembler.toDto(character);

        assertThat(dto.getSkills().get(0).getModifier()).isNull();
    }

    // --- feats D18, D19, D21; A9 ---

    private static Feature featSelection(long id, String name, SelectionType type, int picks) {
        Feature selection = new Feature(id, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        selection.setName(name);
        selection.setKind(FeatureKind.CHOICE);
        selection.setSelectionType(type);
        selection.getPickCounts().add(new FeaturePickCount(null, selection, 1, picks));
        return selection;
    }

    private static Feature featOption(long id, Feature selection, String name) {
        Feature option = new Feature(id, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        option.setName(name);
        option.setKind(FeatureKind.OPTION);
        option.setParentFeature(selection);
        selection.getOptions().add(option);
        return option;
    }

    private static Feature nestedUnder(Feature option, Feature selection) {
        selection.setParentFeature(option);
        option.getOptions().add(selection);
        return selection;
    }

    @Test
    void mapsEveryFeatWithItsPicksInTreeOrder() { // D18, A9
        Character entity = new Character();
        entity.setConstitution(14);

        Feat initiate = new Feat(1L, null, "Magic Initiate (Nox)");
        Feature spellList = featSelection(10L, "Spell List", SelectionType.OPTIONS, 1);
        spellList.setFeat(initiate);
        initiate.getFeatures().add(spellList);
        Feature wizard = featOption(11L, spellList, "Wizard");
        Feature cleric = featOption(12L, spellList, "Cleric");
        Feature cantrips = nestedUnder(wizard, featSelection(13L, "Cantrips", SelectionType.SPELLS, 2));
        Feature ability = nestedUnder(wizard, featSelection(14L, "Spellcasting Ability", SelectionType.ABILITY, 1));
        ability.setAbilityPurpose(AbilityPurpose.SPELLCASTING);
        nestedUnder(cleric, featSelection(15L, "Cleric Cantrips", SelectionType.SPELLS, 2));
        Spell fireBolt = new Spell();
        fireBolt.setId(20L);
        fireBolt.setName("Fire Bolt");
        CharacterFeat initiateRow = new CharacterFeat(100L, entity, "Magic Initiate", initiate, 0);
        initiateRow.getPicks().add(CharacterFeatPick.option(initiateRow, spellList, wizard));
        initiateRow.getPicks().add(CharacterFeatPick.spell(initiateRow, cantrips, fireBolt));
        initiateRow.getPicks().add(CharacterFeatPick.ability(initiateRow, ability, Ability.INT));

        Feat resilient = new Feat(2L, null, "Resilient");
        Feature increase = featSelection(20L, "Ability", SelectionType.ABILITY, 1);
        increase.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        increase.setFeat(resilient);
        resilient.getFeatures().add(increase);
        CharacterFeat resilientRow = new CharacterFeat(101L, entity, "Resilient", resilient, 1);
        resilientRow.getPicks().add(CharacterFeatPick.ability(resilientRow, increase, Ability.CON));

        CharacterFeat unlinkedRow = new CharacterFeat(102L, entity, "Halfling Origin", null, 2);
        entity.getFeats().addAll(List.of(initiateRow, resilientRow, unlinkedRow));

        CharacterDTO dto = assembler.toDto(entity);

        assertThat(dto.getFeats()).extracting(CharacterFeatDTO::getId, CharacterFeatDTO::getFeatName,
                        CharacterFeatDTO::getFeatId, CharacterFeatDTO::getLinkedFeatName, CharacterFeatDTO::isLinked)
                .containsExactly(
                        tuple(100L, "Magic Initiate", 1L, "Magic Initiate (Nox)", true),
                        tuple(101L, "Resilient", 2L, "Resilient", true),
                        tuple(102L, "Halfling Origin", null, null, false));
        // Spell List, then the Selections under the picked Wizard (Cleric's
        // don't count), each Selection's missing picks right after its own.
        assertThat(dto.getFeats().get(0).getPicks())
                .extracting(CharacterFeatPickDTO::getSelectionName, CharacterFeatPickDTO::getValue,
                        CharacterFeatPickDTO::getValueType)
                .containsExactly(
                        tuple("Spell List", "Wizard", FeatPickValueType.OPTION),
                        tuple("Cantrips", "Fire Bolt", FeatPickValueType.SPELL),
                        tuple("Cantrips", null, FeatPickValueType.MISSING),
                        tuple("Spellcasting Ability", "INT", FeatPickValueType.ABILITY));
        assertThat(dto.getFeats().get(0).getPicks().get(1).getSelectionId()).isEqualTo(13L);
        assertThat(dto.getFeats().get(1).getPicks())
                .extracting(CharacterFeatPickDTO::getValue).containsExactly("CON");
        assertThat(dto.getFeats().get(2).getPicks()).isEmpty();
        // Character creation B2a D2 (replaces feats D19): a SCORE_INCREASE pick
        // raises the score; a SPELLCASTING pick doesn't.
        assertThat(dto.getConstitution().getValue()).isEqualTo(15);
        assertThat(dto.getConstitution().getModifications())
                .extracting(ModificationDTO::getLabel, ModificationDTO::getValue)
                .containsExactly(tuple("Resilient", 1));
    }

    // B2b F7: a skill pick shows the skill's name, a value pick its display
    // name (the constant's name when it is not a constant of the choice).
    @Test
    void proficiencyPicksAreShown() {
        Character entity = new Character();
        Feat skilled = new Feat(3L, null, "Skilled");
        Feature selection = featSelection(30L, "Proficiencies", SelectionType.PROFICIENCY, 3);
        selection.setProficiencyCategory(ProficiencyCategory.SKILL);
        selection.setSecondProficiencyCategory(ProficiencyCategory.TOOL);
        selection.setFeat(skilled);
        skilled.getFeatures().add(selection);
        SkillDefinition stealth = new SkillDefinition(40L, "Stealth", Ability.DEX, Set.of());
        CharacterFeat row = new CharacterFeat(103L, entity, "Skilled", skilled, 0);
        row.getPicks().add(CharacterFeatPick.skill(row, selection, stealth));
        row.getPicks().add(CharacterFeatPick.value(row, selection, "THIEVES_TOOLS"));
        row.getPicks().add(CharacterFeatPick.value(row, selection, "BANJO"));
        entity.getFeats().add(row);

        CharacterDTO dto = assembler.toDto(entity);

        assertThat(dto.getFeats().get(0).getPicks())
                .extracting(CharacterFeatPickDTO::getSelectionId, CharacterFeatPickDTO::getSelectionName,
                        CharacterFeatPickDTO::getValue, CharacterFeatPickDTO::getValueType)
                .containsExactly(
                        tuple(30L, "Proficiencies", "Stealth", FeatPickValueType.PROFICIENCY),
                        tuple(30L, "Proficiencies", "Thieves' Tools", FeatPickValueType.PROFICIENCY),
                        tuple(30L, "Proficiencies", "BANJO", FeatPickValueType.PROFICIENCY));
    }

    // B2b P8: a feat whose FEAT choice is not open (here: no class has it) is
    // not on the sheet; a feat that is not attached to a choice always is.
    @Test
    void inactiveFeatsAreNotListed() {
        Character entity = new Character();
        CharacterFeat fromThePdf = new CharacterFeat(104L, entity, "Alert", null, 0);
        CharacterFeat onAClosedChoice = new CharacterFeat(105L, entity, "Tough", null, 1);
        onAClosedChoice.setChoiceFeature(featSelection(50L, "Feat", SelectionType.FEAT, 1));
        entity.getFeats().addAll(List.of(fromThePdf, onAClosedChoice));

        assertThat(assembler.toDto(entity).getFeats()).extracting(CharacterFeatDTO::getId).containsExactly(104L);
    }

    @Test
    void aCharacterWithoutFeatsHasAnEmptyList() {
        assertThat(assembler.toDto(new Character()).getFeats()).isEmpty();
    }

    // --- derived-sheet-values D9 ---

    private static Character sheetCharacter() {
        Character character = new Character();
        character.setStrength(10);
        character.setDexterity(14);
        character.setConstitution(12);
        character.setIntelligence(10);
        character.setWisdom(10);
        character.setCharisma(10);
        return character;
    }

    @Test
    void passiveModificationsAppearWithOriginPassiveAndTheirLabel() {
        Character character = sheetCharacter();
        Feature defense = new Feature();
        defense.setName("Defense");
        defense.setLevel(1);
        defense.setKind(FeatureKind.GRANTED);
        Passive passive = new Passive(null, defense, "Defense", null, new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        ModificationEffect effect = new ModificationEffect();
        effect.setPassive(passive);
        effect.setTargetType(ModificationTargetType.ADJUSTABLE_VALUE);
        effect.setAdjustableValue(AdjustableValue.ARMOR_CLASS);
        effect.setType(ModificationType.BONUS);
        effect.setValueSource(ValueSource.FLAT);
        effect.setFlatValue(1);
        effect.setLabel("Defense Fighting Style");
        passive.getModificationEffects().add(effect);
        defense.setPassives(new ArrayList<>(List.of(passive)));
        Feat feat = new Feat(9L, null, "Defense");
        feat.getFeatures().add(defense);
        character.getFeats().add(new CharacterFeat(1L, character, "Defense", feat, 0));

        CharacterDTO dto = assembler.toDto(character);

        assertThat(dto.getArmorClass().getValue()).isEqualTo(10 + 2 + 1);
        assertThat(dto.getArmorClass().getModifications())
                .extracting(ModificationDTO::getOrigin, ModificationDTO::getLabel, ModificationDTO::getValue)
                .containsExactly(tuple(ModificationOrigin.PASSIVE, "Defense Fighting Style", 1));
    }

    @Test
    void derivedFieldsAreCalculatedValues() {
        Character character = sheetCharacter();
        character.setSize(SizeEnum.LARGE);
        Class entry = new Class();
        entry.setCharacter(character);
        entry.setLevel(5);
        entry.setFirstClass(true);
        character.getClasses().add(entry);
        SkillDefinition perception = new SkillDefinition(1L, "Perception", Ability.WIS, Set.of());
        CharacterSkill skill = new CharacterSkill();
        skill.setCharacter(character);
        skill.setSkillDefinition(perception);
        skill.setGoverningAbility(Ability.WIS);
        skill.setProficiency(ProficencyLevel.FULL);
        character.getSkills().add(skill);

        CharacterDTO dto = assembler.toDto(character);

        assertThat(dto.getProficiencyBonus().getValue()).isEqualTo(3);
        assertThat(dto.getMaxHp().getValue()).isEqualTo(1 * 5); // unlinked entry: CON +1 per level only
        assertThat(dto.getPassivePerception().getValue()).isEqualTo(10 + 0 + 3);
        assertThat(dto.getPassiveInsight().getValue()).isEqualTo(10);
        assertThat(dto.getPassiveInvestigation().getValue()).isEqualTo(10);
        assertThat(dto.getCarryingCapacity()).isEqualTo(10 * 15 * 2);
        assertThat(dto.getPushDragLift()).isEqualTo(10 * 30 * 2);
        assertThat(dto.getSize()).isEqualTo(SizeEnum.LARGE);
        assertThat(dto.getSkills().get(0).getProficiency()).isEqualTo(ProficencyLevel.FULL);
        assertThat(dto.getSkills().get(0).getModifier().getValue()).isEqualTo(3);
    }

    @Test
    void anUnderivablePassiveIsNull() {
        CharacterDTO dto = assembler.toDto(new Character());

        assertThat(dto.getPassivePerception()).isNull();
        assertThat(dto.getMaxHp()).isNull();
        assertThat(dto.getCarryingCapacity()).isNull();
        assertThat(dto.getProficiencyBonus().getValue()).isEqualTo(2);
    }

    @Test
    void classDtoCarriesFirstClass() {
        Character character = sheetCharacter();
        Class first = new Class();
        first.setId(1L);
        first.setCharacter(character);
        first.setLevel(2);
        first.setFirstClass(true);
        Class second = new Class();
        second.setId(2L);
        second.setCharacter(character);
        second.setLevel(1);
        Class wronglyFlagged = new Class();
        wronglyFlagged.setId(3L);
        wronglyFlagged.setCharacter(character);
        wronglyFlagged.setLevel(1);
        wronglyFlagged.setFirstClass(true);
        character.getClasses().addAll(List.of(first, second, wronglyFlagged));

        CharacterDTO dto = assembler.toDto(character);

        // Only the entry the calculator treats as first is flagged.
        assertThat(dto.getClasses()).extracting(ClassDTO::getId, ClassDTO::isFirstClass)
                .containsExactly(tuple(1L, true), tuple(2L, false), tuple(3L, false));
    }

    @Test
    void encumberedAndPushWeightAreGone() throws Exception {
        Character character = sheetCharacter();
        character.setCarriedWeight(80);
        character.setEncumberedWeight(150);
        character.setPushWeight(300);

        com.fasterxml.jackson.databind.JsonNode json = new com.fasterxml.jackson.databind.ObjectMapper()
                .valueToTree(assembler.toDto(character));

        assertThat(json.has("encumberedWeight")).isFalse();
        assertThat(json.has("pushWeight")).isFalse();
        assertThat(json.get("carriedWeight").asInt()).isEqualTo(80);
        assertThat(json.get("carryingCapacity").asInt()).isEqualTo(150);
        assertThat(json.get("pushDragLift").asInt()).isEqualTo(300);
    }
}
