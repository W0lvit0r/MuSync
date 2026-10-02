package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.services.CharacterDraftValidator;
import org.wolvitor.CharacterSheet.services.CharacterEditorService;
import org.wolvitor.CharacterSheet.services.CharacterFeatValidator;
import org.wolvitor.CharacterSheet.services.CharacterPickValidator;
import org.wolvitor.CharacterSheet.utils.CharacterDtoAssembler;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.services.FeatCatalog;
import org.wolvitor.Classes.services.SpeciesCatalog;
import org.wolvitor.Classes.services.SpeciesLinker;
import org.wolvitor.Classes.services.SubclassCatalog;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.CharacterSheet.CharacterDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterEditorDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterDraftDTO;
import org.wolvitor.dtos.CharacterSheet.ClassEntryDraftDTO;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.FeatureSelectionValue;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.dtos.CharacterSheet.CharacterSkillDTO;
import org.wolvitor.dtos.CharacterSheet.ModificationDTO;
import org.wolvitor.dtos.CharacterSheet.PickDraftDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.CharacterSheetView;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SizeEnum;
import org.wolvitor.enums.ValueSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// A native character stores inputs only; the sheet is derived on read. This
// runs the real schema: create, flush, reload from the database, derive.
@Import({CharacterEditorService.class, org.wolvitor.Inventory.services.CharacterInventoryService.class, CharacterDraftValidator.class, CharacterPickValidator.class, SubclassCatalog.class,
        CharacterFeatValidator.class, FeatCatalog.class, SpeciesCatalog.class, SpeciesLinker.class, CharacterDtoAssembler.class, SheetCalculator.class})
@TestPropertySource(properties = {
        "spring.datasource.hikari.maximum-pool-size=3",
        "spring.datasource.hikari.minimum-idle=1"
})
class NativeCharacterRoundTripTest extends PostgresMigrationTestBase {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private CharacterEditorService service;
    @Autowired
    private CharacterRepository characterRepository;
    @Autowired
    private CharacterDtoAssembler assembler;

    @Test
    void fighterThreeDerivesFromStoredInputsAfterReload() {
        User player = entityManager.persist(new User(null, "Player", "player@native-round-trip.invalid", null, null, true, null));
        Campaign campaign = entityManager.persist(new Campaign("Native Round Trip", "code-native-rt",
                new ArrayList<>(List.of(player)), player, Collections.emptyList(),
                new SettingsEntity(null, "Native Round Trip", false)));
        CharacterClass fighter = new CharacterClass(null, null, "Round Trip Fighter", new ArrayList<>());
        fighter.setHitDie(Die.D10);
        fighter.getSavingThrowProficiencies().addAll(List.of(Ability.STR, Ability.CON));
        entityManager.persist(fighter);
        Species parent = entityManager.persist(new Species(null, null, null, "Round Trip Parent"));
        Species dwarf = new Species(null, null, parent, "Round Trip Dwarf");
        dwarf.getSizes().add(SizeEnum.MEDIUM);
        entityManager.persist(dwarf);
        parent.getSubspecies().add(dwarf);
        entityManager.flush();

        CharacterDraftDTO draft = new CharacterDraftDTO();
        draft.setName("Thorin");
        ClassEntryDraftDTO entry = new ClassEntryDraftDTO();
        entry.setClassId(fighter.getId());
        entry.setLevel(3);
        draft.setClasses(new ArrayList<>(List.of(entry)));
        draft.setSpeciesId(dwarf.getId());
        Map<Ability, Integer> scores = new EnumMap<>(Ability.class);
        for (Ability ability : Ability.values()) {
            scores.put(ability, 10);
        }
        scores.put(Ability.CON, 14);
        draft.setAbilities(scores);

        ResponseEntity<?> response = service.create(campaign.getId(), player.getId(), draft);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long id = ((CharacterDTO) response.getBody()).getId();
        entityManager.flush();
        entityManager.clear();

        Character reloaded = characterRepository.findById(id).orElseThrow();
        CharacterDTO dto = assembler.toDto(reloaded);

        assertThat(dto.getProficiencyBonus().getValue()).isEqualTo(2);
        // 10 (first level) + 6 + 6 (two average d10 levels) + 3 x 2 (CON 14 = +2 per level) = 28
        assertThat(dto.getMaxHp().getValue()).isEqualTo(28);
        assertThat(dto.isSavingThrowStrengthProficient()).isTrue();
        assertThat(dto.isSavingThrowConstitutionProficient()).isTrue();
        assertThat(dto.isSavingThrowDexterityProficient()).isFalse();
        assertThat(dto.isSavingThrowIntelligenceProficient()).isFalse();
        assertThat(dto.isSavingThrowWisdomProficient()).isFalse();
        assertThat(dto.isSavingThrowCharismaProficient()).isFalse();
    }

    @Test
    void updateAddsASecondClassAndTheEditorReturnsTheNewInputs() {
        User player = entityManager.persist(new User(null, "Player", "player@native-update.invalid", null, null, true, null));
        Campaign campaign = entityManager.persist(new Campaign("Native Update", "code-native-up",
                new ArrayList<>(List.of(player)), player, Collections.emptyList(),
                new SettingsEntity(null, "Native Update", false)));
        CharacterClass fighter = new CharacterClass(null, null, "Update Fighter", new ArrayList<>());
        fighter.setHitDie(Die.D10);
        entityManager.persist(fighter);
        CharacterClass wizard = new CharacterClass(null, null, "Update Wizard", new ArrayList<>());
        wizard.setHitDie(Die.D6);
        entityManager.persist(wizard);
        Species parent = entityManager.persist(new Species(null, null, null, "Update Parent"));
        Species dwarf = new Species(null, null, parent, "Update Dwarf");
        dwarf.getSizes().add(SizeEnum.MEDIUM);
        entityManager.persist(dwarf);
        parent.getSubspecies().add(dwarf);
        entityManager.flush();

        CharacterDraftDTO draft = new CharacterDraftDTO();
        draft.setName("Thorin");
        draft.setClasses(new ArrayList<>(List.of(classEntry(fighter.getId(), 3))));
        draft.setSpeciesId(dwarf.getId());
        Map<Ability, Integer> scores = new EnumMap<>(Ability.class);
        for (Ability ability : Ability.values()) {
            scores.put(ability, 10);
        }
        draft.setAbilities(scores);
        Long id = ((CharacterDTO) service.create(campaign.getId(), player.getId(), draft).getBody()).getId();
        entityManager.flush();
        entityManager.clear();

        draft.setClasses(new ArrayList<>(List.of(classEntry(fighter.getId(), 3), classEntry(wizard.getId(), 2))));
        scores.put(Ability.CON, 14);
        ResponseEntity<?> response = service.update(campaign.getId(), player.getId(), id, draft);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        entityManager.flush();
        entityManager.clear();

        CharacterDTO dto = assembler.toDto(characterRepository.findById(id).orElseThrow());
        // fighter 3 first: 10 + 6 + 6; wizard 2: 4 + 4 (average d6); CON 14 = +2 x 5 levels
        assertThat(dto.getMaxHp().getValue()).isEqualTo(40);

        entityManager.clear();
        CharacterEditorDTO editor = (CharacterEditorDTO) service.getForEdit(campaign.getId(), player.getId(), id).getBody();
        assertThat(editor.getAbilities().get(Ability.CON)).isEqualTo(14);
        assertThat(editor.getClasses()).extracting(ClassEntryDraftDTO::getClassId)
                .containsExactly(fighter.getId(), wizard.getId());
        assertThat(editor.getClasses()).extracting(ClassEntryDraftDTO::getLevel).containsExactly(3, 2);
    }

    // character_spells.character_class_id is ON DELETE SET NULL on Postgres;
    // the update must delete the removed entry's spell rows itself rather
    // than leave them detached.
    @Test
    void removingAClassDeletesItsSpellRowsOnPostgres() {
        User player = entityManager.persist(new User(null, "Player", "player@native-spells.invalid", null, null, true, null));
        Campaign campaign = entityManager.persist(new Campaign("Native Spells", "code-native-sp",
                new ArrayList<>(List.of(player)), player, Collections.emptyList(),
                new SettingsEntity(null, "Native Spells", false)));
        CharacterClass fighter = new CharacterClass(null, null, "Spells Fighter", new ArrayList<>());
        fighter.setHitDie(Die.D10);
        entityManager.persist(fighter);
        CharacterClass wizard = new CharacterClass(null, null, "Spells Wizard", new ArrayList<>());
        wizard.setHitDie(Die.D6);
        entityManager.persist(wizard);
        Species parent = entityManager.persist(new Species(null, null, null, "Spells Parent"));
        Species dwarf = new Species(null, null, parent, "Spells Dwarf");
        dwarf.getSizes().add(SizeEnum.MEDIUM);
        entityManager.persist(dwarf);
        parent.getSubspecies().add(dwarf);
        Spell bolt = entityManager.persist(new Spell(null, null, "Round Trip Bolt", 0, SpellSchool.EVOCATION,
                CastingTime.ACTION, 1, RangeType.RANGED, 30, AreaOfEffectShape.NONE, null, null, true, false, false,
                null, false, false, 0, DurationUnit.INSTANTANEOUS, "A spell.", ""));
        entityManager.flush();

        CharacterDraftDTO draft = new CharacterDraftDTO();
        draft.setName("Thorin");
        draft.setClasses(new ArrayList<>(List.of(classEntry(fighter.getId(), 3), classEntry(wizard.getId(), 2))));
        draft.setSpeciesId(dwarf.getId());
        Map<Ability, Integer> scores = new EnumMap<>(Ability.class);
        for (Ability ability : Ability.values()) {
            scores.put(ability, 10);
        }
        draft.setAbilities(scores);
        Long id = ((CharacterDTO) service.create(campaign.getId(), player.getId(), draft).getBody()).getId();
        entityManager.flush();
        entityManager.clear();

        Character character = characterRepository.findById(id).orElseThrow();
        org.wolvitor.CharacterSheet.entities.Class wizardEntry = character.getClasses().stream()
                .filter(e -> e.getLinkedClass().getId().equals(wizard.getId())).findFirst().orElseThrow();
        CharacterSpell row = new CharacterSpell(null, character, entityManager.find(Spell.class, bolt.getId()), true, true);
        row.setCharacterClass(wizardEntry);
        entityManager.persist(row);
        entityManager.flush();
        Long rowId = row.getId();
        entityManager.clear();

        draft.setClasses(new ArrayList<>(List.of(classEntry(fighter.getId(), 3))));
        ResponseEntity<?> response = service.update(campaign.getId(), player.getId(), id, draft);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        entityManager.flush();
        entityManager.clear();

        assertThat(entityManager.find(CharacterSpell.class, rowId)).isNull();
        assertThat(characterRepository.findById(id).orElseThrow().getClasses()).hasSize(1);
    }

    // Fighting Style: Defense and two skills survive the real schema and a
    // fresh persistence context: sheet AC +1, both skills proficient, picks
    // returned by the editor route.
    @Test
    void picksSurviveAReloadOnPostgres() {
        User player = entityManager.persist(new User(null, "Player", "player@native-picks.invalid", null, null, true, null));
        Campaign campaign = entityManager.persist(new Campaign("Native Picks", "code-native-pk",
                new ArrayList<>(List.of(player)), player, Collections.emptyList(),
                new SettingsEntity(null, "Native Picks", false)));
        SkillDefinition athletics = skill("Picks Athletics", Ability.STR);
        SkillDefinition history = skill("Picks History", Ability.INT);
        SkillDefinition insight = skill("Picks Insight", Ability.WIS);
        CharacterClass fighter = new CharacterClass(null, null, "Picks Fighter", new ArrayList<>());
        fighter.setHitDie(Die.D10);
        entityManager.persist(fighter);

        Feature style = choice(fighter, "Fighting Style", SelectionType.OPTIONS);
        option(style, "Archery");
        Feature defense = option(style, "Defense");
        Passive plusOne = new Passive(null, defense, "Defense", null, new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        ModificationEffect bonus = new ModificationEffect();
        bonus.setPassive(plusOne);
        bonus.setType(ModificationType.BONUS);
        bonus.setValueSource(ValueSource.FLAT);
        bonus.setFlatValue(1);
        bonus.setLabel("Defense");
        bonus.setTargetType(ModificationTargetType.ADJUSTABLE_VALUE);
        bonus.setAdjustableValue(AdjustableValue.ARMOR_CLASS);
        plusOne.getModificationEffects().add(bonus);
        defense.setPassives(new ArrayList<>(List.of(plusOne)));
        Feature skills = choice(fighter, "Skills", SelectionType.PROFICIENCY);
        skills.setProficiencyCategory(ProficiencyCategory.SKILL);
        skills.getPickCounts().clear();
        skills.getPickCounts().add(new FeaturePickCount(null, skills, 1, 2));
        for (SkillDefinition def : List.of(athletics, history, insight)) {
            skills.getAllowedValues().add(FeatureSelectionValue.skill(skills, def));
        }
        entityManager.persist(style);
        entityManager.persist(skills);

        Species parent = entityManager.persist(new Species(null, null, null, "Picks Parent"));
        Species dwarf = new Species(null, null, parent, "Picks Dwarf");
        dwarf.getSizes().add(SizeEnum.MEDIUM);
        entityManager.persist(dwarf);
        parent.getSubspecies().add(dwarf);
        entityManager.flush();

        CharacterDraftDTO draft = new CharacterDraftDTO();
        draft.setName("Thorin");
        draft.setClasses(new ArrayList<>(List.of(classEntry(fighter.getId(), 1))));
        draft.setSpeciesId(dwarf.getId());
        Map<Ability, Integer> scores = new EnumMap<>(Ability.class);
        for (Ability ability : Ability.values()) {
            scores.put(ability, 10);
        }
        draft.setAbilities(scores);
        int plainAc = ((CharacterDTO) service.create(campaign.getId(), player.getId(), draft).getBody())
                .getArmorClass().getValue();
        PickDraftDTO stylePick = new PickDraftDTO();
        stylePick.setFeatureId(style.getId());
        stylePick.setOptionIds(List.of(defense.getId()));
        PickDraftDTO skillPick = new PickDraftDTO();
        skillPick.setFeatureId(skills.getId());
        skillPick.setSkillIds(List.of(athletics.getId(), history.getId()));
        draft.setPicks(List.of(stylePick, skillPick));
        ResponseEntity<?> response = service.create(campaign.getId(), player.getId(), draft);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long id = ((CharacterDTO) response.getBody()).getId();
        entityManager.flush();
        entityManager.clear();

        CharacterDTO dto = assembler.toDto(characterRepository.findById(id).orElseThrow());

        assertThat(dto.getArmorClass().getValue()).isEqualTo(plainAc + 1);
        assertThat(dto.getSkills()).filteredOn(s -> s.getProficiency() == ProficencyLevel.FULL)
                .extracting(CharacterSkillDTO::getSkillName)
                .containsExactlyInAnyOrder("Picks Athletics", "Picks History");
        entityManager.clear();
        CharacterEditorDTO editor = (CharacterEditorDTO) service.getForEdit(campaign.getId(), player.getId(), id).getBody();
        assertThat(editor.getPicks()).extracting(PickDraftDTO::getFeatureId).containsExactly(style.getId(), skills.getId());
        assertThat(editor.getPicks().get(0).getOptionIds()).containsExactly(defense.getId());
        assertThat(editor.getPicks().get(1).getSkillIds()).containsExactly(athletics.getId(), history.getId());
    }

    // B2a: a native character's scores are base + increases, with no
    // adjustment rows. Hill dwarf CON +2; a fighter's level-4 Ability Score
    // Improvement spent on STR twice.
    @Test
    void nativeHillDwarfFighterFourWithAsi() {
        User player = entityManager.persist(new User(null, "Player", "player@native-asi.invalid", null, null, true, null));
        Campaign campaign = entityManager.persist(new Campaign("Native Asi", "code-native-asi",
                new ArrayList<>(List.of(player)), player, Collections.emptyList(),
                new SettingsEntity(null, "Native Asi", false)));
        CharacterClass fighter = new CharacterClass(null, null, "Asi Fighter", new ArrayList<>());
        fighter.setHitDie(Die.D10);
        entityManager.persist(fighter);
        Feature asi = choice(fighter, "Ability Score Improvement", SelectionType.OPTIONS);
        asi.setLevel(4);
        asi.getPickCounts().get(0).setLevel(4);
        Feature increaseScores = option(asi, "Ability Score Increase");
        increaseScores.setLevel(4);
        Feature abilities = new Feature();
        abilities.setName("Abilities");
        abilities.setLevel(4);
        abilities.setKind(FeatureKind.CHOICE);
        abilities.setSelectionType(SelectionType.ABILITY);
        abilities.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        abilities.setAllowRepeat(true);
        abilities.getSelectionAbilities().addAll(List.of(Ability.values()));
        abilities.getPickCounts().add(new FeaturePickCount(null, abilities, 4, 2));
        abilities.setParentFeature(increaseScores);
        increaseScores.getOptions().add(abilities);
        entityManager.persist(asi);

        Species parent = entityManager.persist(new Species(null, null, null, "Asi Dwarf"));
        Species hillDwarf = new Species(null, null, parent, "Asi Hill Dwarf");
        hillDwarf.getSizes().add(SizeEnum.MEDIUM);
        Feature trait = new Feature();
        trait.setName("Ability Score Increase");
        trait.setLevel(1);
        trait.setKind(FeatureKind.GRANTED);
        Passive conPlusTwo = new Passive(null, trait, "Ability Score Increase", null, new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        ModificationEffect bonus = new ModificationEffect();
        bonus.setPassive(conPlusTwo);
        bonus.setType(ModificationType.BONUS);
        bonus.setValueSource(ValueSource.FLAT);
        bonus.setFlatValue(2);
        bonus.setLabel("Ability Score Increase");
        bonus.setTargetType(ModificationTargetType.ADJUSTABLE_VALUE);
        bonus.setAdjustableValue(AdjustableValue.CONSTITUTION);
        conPlusTwo.getModificationEffects().add(bonus);
        trait.setPassives(new ArrayList<>(List.of(conPlusTwo)));
        hillDwarf.adopt(trait);
        hillDwarf.getFeatures().add(trait);
        entityManager.persist(hillDwarf);
        parent.getSubspecies().add(hillDwarf);
        entityManager.flush();

        CharacterDraftDTO draft = new CharacterDraftDTO();
        draft.setName("Thorin");
        draft.setClasses(new ArrayList<>(List.of(classEntry(fighter.getId(), 4))));
        draft.setSpeciesId(hillDwarf.getId());
        Map<Ability, Integer> scores = new EnumMap<>(Ability.class);
        for (Ability ability : Ability.values()) {
            scores.put(ability, 10);
        }
        scores.put(Ability.CON, 14);
        scores.put(Ability.STR, 15);
        draft.setAbilities(scores);
        PickDraftDTO asiPick = new PickDraftDTO();
        asiPick.setFeatureId(asi.getId());
        asiPick.setOptionIds(List.of(increaseScores.getId()));
        PickDraftDTO abilityPick = new PickDraftDTO();
        abilityPick.setFeatureId(abilities.getId());
        abilityPick.setAbilities(List.of("STR", "STR"));
        draft.setPicks(List.of(asiPick, abilityPick));

        ResponseEntity<?> response = service.create(campaign.getId(), player.getId(), draft);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long id = ((CharacterDTO) response.getBody()).getId();
        entityManager.flush();
        entityManager.clear();

        Character reloaded = characterRepository.findById(id).orElseThrow();
        CharacterDTO dto = assembler.toDto(reloaded);

        assertThat(dto.getConstitution().getValue()).isEqualTo(16);
        assertThat(dto.getConstitution().getModifications())
                .extracting(ModificationDTO::getLabel, ModificationDTO::getValue)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Asi Hill Dwarf: Ability Score Increase", 2));
        assertThat(dto.getStrength().getValue()).isEqualTo(17);
        assertThat(dto.getStrength().getModifications())
                .extracting(ModificationDTO::getLabel, ModificationDTO::getValue)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Asi Fighter: Ability Score Improvement", 1),
                        org.assertj.core.groups.Tuple.tuple("Asi Fighter: Ability Score Improvement", 1));
        assertThat(dto.getDexterity().getValue()).isEqualTo(10);
        assertThat(dto.getDexterity().getModifications()).isEmpty();
        assertThat(reloaded.isImported()).isFalse();
        assertThat(reloaded.getStrength()).isEqualTo(15);
        assertThat(reloaded.getConstitution()).isEqualTo(14);
        assertThat(reloaded.getValueModifications()).isEmpty();
        assertThat(reloaded.getSavingThrowModifications()).isEmpty();
        entityManager.clear();
        CharacterEditorDTO editor = (CharacterEditorDTO) service.getForEdit(campaign.getId(), player.getId(), id).getBody();
        assertThat(editor.isImported()).isFalse();
        assertThat(editor.getAdjustments()).isEmpty();
        assertThat(editor.getAbilities()).containsEntry(Ability.STR, 15).containsEntry(Ability.CON, 14);
    }

    private SkillDefinition skill(String name, Ability main) {
        SkillDefinition def = new SkillDefinition();
        def.setName(name);
        def.setMainAbility(main);
        def.getViews().add(CharacterSheetView.EXPLORATION);
        return entityManager.persist(def);
    }

    private static Feature choice(CharacterClass cls, String name, SelectionType type) {
        Feature feature = new Feature();
        feature.setName(name);
        feature.setLevel(1);
        feature.setKind(FeatureKind.CHOICE);
        feature.setSelectionType(type);
        feature.getPickCounts().add(new FeaturePickCount(null, feature, 1, 1));
        cls.adopt(feature);
        cls.getFeatures().add(feature);
        return feature;
    }

    private static Feature option(Feature choice, String name) {
        Feature option = new Feature();
        option.setName(name);
        option.setLevel(1);
        option.setKind(FeatureKind.OPTION);
        option.setParentFeature(choice);
        choice.getOptions().add(option);
        return option;
    }

    private static ClassEntryDraftDTO classEntry(Long classId, int level) {
        ClassEntryDraftDTO entry = new ClassEntryDraftDTO();
        entry.setClassId(classId);
        entry.setLevel(level);
        return entry;
    }
}
