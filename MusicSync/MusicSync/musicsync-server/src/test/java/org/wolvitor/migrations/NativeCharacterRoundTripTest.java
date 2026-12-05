package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.FeatPrerequisite;
import org.wolvitor.dtos.CharacterSheet.DraftFieldErrorDTO;
import org.wolvitor.dtos.CharacterSheet.FeatDraftDTO;
import org.wolvitor.enums.FeatPrerequisiteType;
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
import org.wolvitor.CharacterSheet.services.CasterProgressionResolver;
import org.wolvitor.CharacterSheet.services.CharacterUseStateService;
import org.wolvitor.CharacterSheet.services.SpellBudgetCalculator;
import org.wolvitor.CharacterSheet.services.SpellSlotCalculator;
import org.wolvitor.CharacterSheet.services.SpellbookAssembler;
import org.wolvitor.CharacterSheet.services.SpellcastingCalculator;
import org.wolvitor.Spells.entities.SpellList;
import org.wolvitor.Spells.services.SpellUpcastResolver;
import org.wolvitor.dtos.CharacterSheet.GrantedSpellDTO;
import org.wolvitor.dtos.CharacterSheet.RestRequestDTO;
import org.wolvitor.dtos.CharacterSheet.SpellbookDTO;
import org.wolvitor.dtos.CharacterSheet.UseStateRequestDTO;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.SpellChoiceAccess;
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
        org.wolvitor.Classes.services.BackgroundCatalog.class,
        CharacterFeatValidator.class, FeatCatalog.class, SpeciesCatalog.class, SpeciesLinker.class, CharacterDtoAssembler.class, SheetCalculator.class,
        org.wolvitor.CharacterSheet.services.SpellChoiceRules.class, org.wolvitor.Spells.services.ClassSpellLists.class,
        // B3a Task 7: the spellbook and the use-state routes over a created character.
        SpellbookAssembler.class, SpellSlotCalculator.class, SpellBudgetCalculator.class, SpellcastingCalculator.class,
        CasterProgressionResolver.class, SpellUpcastResolver.class, CharacterUseStateService.class,
        // B3b: the validator asks ClassSpellRules about a draft entry's spells.
        org.wolvitor.CharacterSheet.services.ClassSpellRules.class})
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
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private SpellbookAssembler spellbookAssembler;
    @Autowired
    private CharacterUseStateService useStateService;

    @Test
    void fighterThreeDerivesFromStoredInputsAfterReload() {
        User player = entityManager.persist(new User(null, "Player", "player@native-round-trip.invalid", null, null, true, null, null));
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
        User player = entityManager.persist(new User(null, "Player", "player@native-update.invalid", null, null, true, null, null));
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
        User player = entityManager.persist(new User(null, "Player", "player@native-spells.invalid", null, null, true, null, null));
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
        User player = entityManager.persist(new User(null, "Player", "player@native-picks.invalid", null, null, true, null, null));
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
        User player = entityManager.persist(new User(null, "Player", "player@native-asi.invalid", null, null, true, null, null));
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

    // ---- character creation B2b: feats ----

    // A Variant Human with a FEAT choice; the species' tree follows by cascade.
    private static Species variantHuman(String prefix, Long campaignId) {
        Species human = new Species(null, campaignId, null, prefix + " Variant Human");
        human.getSizes().add(SizeEnum.MEDIUM);
        Feature feat = new Feature();
        feat.setName("Feat");
        feat.setLevel(1);
        feat.setKind(FeatureKind.CHOICE);
        feat.setSelectionType(SelectionType.FEAT);
        feat.getPickCounts().add(new FeaturePickCount(null, feat, 1, 1));
        human.adopt(feat);
        human.getFeatures().add(feat);
        return human;
    }

    private static Feat resilient(Long campaignId) {
        Feat feat = new Feat(null, campaignId, "Round Trip Resilient");
        Feature ability = new Feature();
        ability.setName("Ability Score Increase");
        ability.setLevel(1);
        ability.setKind(FeatureKind.CHOICE);
        ability.setSelectionType(SelectionType.ABILITY);
        ability.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        ability.setGrantsSavingThrow(true);
        ability.getSelectionAbilities().addAll(List.of(Ability.values()));
        ability.getPickCounts().add(new FeaturePickCount(null, ability, 1, 1));
        feat.adopt(ability);
        feat.getFeatures().add(ability);
        return feat;
    }

    private static FeatDraftDTO featEntry(Long featId, Long choiceId, PickDraftDTO... picks) {
        FeatDraftDTO entry = new FeatDraftDTO();
        entry.setFeatId(featId);
        entry.setChoiceFeatureId(choiceId);
        entry.setPicks(new ArrayList<>(List.of(picks)));
        return entry;
    }

    private static Map<Ability, Integer> tens() {
        Map<Ability, Integer> scores = new EnumMap<>(Ability.class);
        for (Ability ability : Ability.values()) {
            scores.put(ability, 10);
        }
        return scores;
    }

    // B2b Task 7: score, save, breakdown, feat row and pick survive a fresh
    // persistence context; an update without the feat removes its effects.
    @Test
    void variantHumanFighterTakesResilient() {
        User player = entityManager.persist(new User(null, "Player", "player@native-feat.invalid", null, null, true, null, null));
        Campaign campaign = entityManager.persist(new Campaign("Native Feat", "code-native-ft",
                new ArrayList<>(List.of(player)), player, Collections.emptyList(),
                new SettingsEntity(null, "Native Feat", false)));
        CharacterClass fighter = new CharacterClass(null, null, "Feat Fighter", new ArrayList<>());
        fighter.setHitDie(Die.D10);
        entityManager.persist(fighter);
        Species human = entityManager.persist(variantHuman("Feat", null));
        Feature featChoice = human.getFeatures().get(0);
        Feat resilient = entityManager.persist(resilient(campaign.getId()));
        Feature ability = resilient.getFeatures().get(0);
        entityManager.flush();

        CharacterDraftDTO draft = new CharacterDraftDTO();
        draft.setName("Aria");
        draft.setClasses(new ArrayList<>(List.of(classEntry(fighter.getId(), 1))));
        draft.setSpeciesId(human.getId());
        Map<Ability, Integer> scores = tens();
        scores.put(Ability.CON, 13);
        draft.setAbilities(scores);
        PickDraftDTO con = new PickDraftDTO();
        con.setFeatureId(ability.getId());
        con.setAbilities(List.of("CON"));
        draft.setFeats(new ArrayList<>(List.of(featEntry(resilient.getId(), featChoice.getId(), con))));

        ResponseEntity<?> response = service.create(campaign.getId(), player.getId(), draft);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long id = ((CharacterDTO) response.getBody()).getId();
        entityManager.flush();
        entityManager.clear();

        Character reloaded = characterRepository.findById(id).orElseThrow();
        assertThat(reloaded.getFeats()).singleElement().satisfies(row -> {
            assertThat(row.getFeatName()).isEqualTo("Round Trip Resilient");
            assertThat(row.getFeat().getId()).isEqualTo(resilient.getId());
            assertThat(row.getChoiceFeature().getId()).isEqualTo(featChoice.getId());
            assertThat(row.getPicks()).singleElement().satisfies(pick -> {
                assertThat(pick.getSelectionFeature().getId()).isEqualTo(ability.getId());
                assertThat(pick.getAbility()).isEqualTo(Ability.CON);
            });
        });
        CharacterDTO dto = assembler.toDto(reloaded);
        assertThat(dto.getConstitution().getValue()).isEqualTo(14);
        assertThat(dto.getConstitution().getModifications())
                .extracting(ModificationDTO::getLabel, ModificationDTO::getValue)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Round Trip Resilient", 1));
        assertThat(dto.isSavingThrowConstitutionProficient()).isTrue();
        assertThat(dto.getFeats()).extracting(f -> f.getFeatName()).containsExactly("Round Trip Resilient");
        entityManager.clear();

        draft.setFeats(new ArrayList<>());
        assertThat(service.update(campaign.getId(), player.getId(), id, draft).getStatusCode()).isEqualTo(HttpStatus.OK);
        entityManager.flush();
        entityManager.clear();

        Character without = characterRepository.findById(id).orElseThrow();
        assertThat(without.getFeats()).isEmpty();
        CharacterDTO after = assembler.toDto(without);
        assertThat(after.getConstitution().getValue()).isEqualTo(13);
        assertThat(after.getConstitution().getModifications()).isEmpty();
        assertThat(after.isSavingThrowConstitutionProficient()).isFalse();
        assertThat(after.getFeats()).isEmpty();
    }

    // B2b P1 on real transactions (this test runs without one of its own, so
    // the service's transaction is the outermost): a new feat whose
    // prerequisite is not met is a 400 and the whole save is rolled back --
    // also the draft's other changes. Everything committed is removed again.
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void newFeatWithUnmetPrerequisiteStoresNothing() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        List<Runnable> cleanup = new ArrayList<>();
        try {
            User player = tx.execute(s -> entityManager.persist(
                    new User(null, "Player", "player@native-rollback.invalid", null, null, true, null, null)));
            cleanup.add(() -> entityManager.remove(entityManager.find(User.class, player.getId())));
            Campaign campaign = tx.execute(s -> entityManager.persist(new Campaign("Native Rollback",
                    "code-native-rb", new ArrayList<>(List.of(entityManager.find(User.class, player.getId()))),
                    entityManager.find(User.class, player.getId()), Collections.emptyList(),
                    new SettingsEntity(null, "Native Rollback", false))));
            cleanup.add(() -> entityManager.remove(entityManager.find(Campaign.class, campaign.getId())));
            CharacterClass fighter = tx.execute(s -> {
                CharacterClass cls = new CharacterClass(null, campaign.getId(), "Rollback Fighter", new ArrayList<>());
                cls.setHitDie(Die.D10);
                return entityManager.persist(cls);
            });
            cleanup.add(() -> entityManager.remove(entityManager.find(CharacterClass.class, fighter.getId())));
            Species human = tx.execute(s -> entityManager.persist(variantHuman("Rollback", campaign.getId())));
            cleanup.add(() -> entityManager.remove(entityManager.find(Species.class, human.getId())));
            Long featChoiceId = human.getFeatures().get(0).getId();
            Feat heavyHitter = tx.execute(s -> {
                Feat feat = new Feat(null, campaign.getId(), "Rollback Heavy Hitter");
                FeatPrerequisite strength = new FeatPrerequisite(null, feat, 0, FeatPrerequisiteType.MIN_ABILITY);
                strength.setValue(13);
                strength.getAbilities().add(Ability.STR);
                feat.getPrerequisites().add(strength);
                return entityManager.persist(feat);
            });
            cleanup.add(() -> entityManager.remove(entityManager.find(Feat.class, heavyHitter.getId())));

            CharacterDraftDTO draft = new CharacterDraftDTO();
            draft.setName("Thorin");
            draft.setClasses(new ArrayList<>(List.of(classEntry(fighter.getId(), 1))));
            draft.setSpeciesId(human.getId());
            draft.setAbilities(tens());
            ResponseEntity<?> created = service.create(campaign.getId(), player.getId(), draft);
            assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            Long id = ((CharacterDTO) created.getBody()).getId();
            cleanup.add(() -> entityManager.remove(entityManager.find(Character.class, id)));

            draft.setName("Changed");
            draft.getAbilities().put(Ability.CON, 14);
            draft.setFeats(new ArrayList<>(List.of(featEntry(heavyHitter.getId(), featChoiceId))));
            ResponseEntity<?> response = service.update(campaign.getId(), player.getId(), id, draft);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            @SuppressWarnings("unchecked")
            List<DraftFieldErrorDTO> errors = (List<DraftFieldErrorDTO>) ((Map<?, ?>) response.getBody()).get("fieldErrors");
            assertThat(errors).singleElement().satisfies(e -> {
                assertThat(e.getField()).isEqualTo("feats[0]");
                assertThat(e.getMessage()).isEqualTo("You don't meet this feat's prerequisites.");
            });
            tx.executeWithoutResult(s -> {
                Character reloaded = characterRepository.findById(id).orElseThrow();
                assertThat(reloaded.getName()).isEqualTo("Thorin");
                assertThat(reloaded.getConstitution()).isEqualTo(10);
                assertThat(reloaded.getFeats()).isEmpty();
            });

            long before = tx.execute(s -> characterRepository.count());
            assertThat(service.create(campaign.getId(), player.getId(), draft).getStatusCode())
                    .isEqualTo(HttpStatus.BAD_REQUEST);
            long after = tx.execute(s -> characterRepository.count());
            assertThat(after).isEqualTo(before);
        } finally {
            Collections.reverse(cleanup);
            cleanup.forEach(step -> tx.executeWithoutResult(s -> step.run()));
        }
    }

    // ---- character creation B3a: picked spells ----

    private Spell wizardSpell(String name, int level) {
        return entityManager.persist(new Spell(null, null, name, level, SpellSchool.EVOCATION,
                CastingTime.ACTION, 1, RangeType.RANGED, 30, AreaOfEffectShape.NONE, null, null, true, false, false,
                null, false, false, 0, DurationUnit.INSTANTANEOUS, "A spell.", ""));
    }

    // A nested SPELLS choice under `option`, limited to `cls`'s list.
    private static Feature nestedSpellChoice(Feature option, String name, int level, int picks, int spellLevel,
                                             CharacterClass cls) {
        Feature choice = new Feature();
        choice.setName(name);
        choice.setLevel(level);
        choice.setKind(FeatureKind.CHOICE);
        choice.setSelectionType(SelectionType.SPELLS);
        choice.setSpellLevel(spellLevel);
        choice.setSpellClass(cls);
        choice.getPickCounts().add(new FeaturePickCount(null, choice, level, picks));
        choice.setParentFeature(option);
        option.getOptions().add(choice);
        return choice;
    }

    private static PickDraftDTO spellPicks(Feature choice, Spell... spells) {
        PickDraftDTO pick = new PickDraftDTO();
        pick.setFeatureId(choice.getId());
        pick.setSpellIds(java.util.Arrays.stream(spells).map(Spell::getId).toList());
        return pick;
    }

    // B3a Task 7: a High Elf's cantrip and Magic Initiate's two cantrips and
    // 1st-level spell reach the spellbook as granted rows after a reload; the
    // 1st-level spell counts once per long rest on its own pick. The feat is
    // taken through the "Feat" option of the Wizard's level-4 Ability Score
    // Improvement.
    @Test
    void highElfWizardWithMagicInitiate() {
        User player = entityManager.persist(new User(null, "Player", "player@native-spell-picks.invalid", null, null, true, null, null));
        Campaign campaign = entityManager.persist(new Campaign("Native Spell Picks", "code-native-spk",
                new ArrayList<>(List.of(player)), player, Collections.emptyList(),
                new SettingsEntity(null, "Native Spell Picks", false)));
        CharacterClass wizard = new CharacterClass(null, null, "Spell Picks Wizard", new ArrayList<>());
        wizard.setHitDie(Die.D6);
        wizard.setSpellcastingAbility(Ability.INT);
        wizard.setCasterProgression(org.wolvitor.enums.CasterProgression.FULL);
        entityManager.persist(wizard);
        Feature asi = choice(wizard, "Ability Score Improvement", SelectionType.OPTIONS);
        asi.setLevel(4);
        asi.getPickCounts().get(0).setLevel(4);
        Feature featOption = option(asi, "Feat");
        featOption.setLevel(4);
        Feature asiFeat = new Feature();
        asiFeat.setName("Feat");
        asiFeat.setLevel(4);
        asiFeat.setKind(FeatureKind.CHOICE);
        asiFeat.setSelectionType(SelectionType.FEAT);
        asiFeat.getPickCounts().add(new FeaturePickCount(null, asiFeat, 4, 1));
        asiFeat.setParentFeature(featOption);
        featOption.getOptions().add(asiFeat);
        entityManager.persist(asi);

        Species elf = entityManager.persist(new Species(null, null, null, "Spell Picks Elf"));
        Species highElf = new Species(null, null, elf, "Spell Picks High Elf");
        highElf.getSizes().add(SizeEnum.MEDIUM);
        highElf.getSpellcastingAbilities().add(Ability.INT);
        Feature elfCantrip = new Feature();
        elfCantrip.setName("Cantrip");
        elfCantrip.setLevel(1);
        elfCantrip.setKind(FeatureKind.CHOICE);
        elfCantrip.setSelectionType(SelectionType.SPELLS);
        elfCantrip.setSpellLevel(0);
        elfCantrip.setSpellClass(wizard);
        elfCantrip.getPickCounts().add(new FeaturePickCount(null, elfCantrip, 1, 1));
        highElf.adopt(elfCantrip);
        highElf.getFeatures().add(elfCantrip);
        entityManager.persist(highElf);
        elf.getSubspecies().add(highElf);

        Feat initiate = new Feat(null, null, "Spell Picks Magic Initiate");
        Feature spellList = new Feature();
        spellList.setName("Spell List");
        spellList.setLevel(1);
        spellList.setKind(FeatureKind.CHOICE);
        spellList.setSelectionType(SelectionType.OPTIONS);
        spellList.getPickCounts().add(new FeaturePickCount(null, spellList, 1, 1));
        initiate.adopt(spellList);
        initiate.getFeatures().add(spellList);
        Feature wizardList = option(spellList, "Wizard");
        Feature cantrips = nestedSpellChoice(wizardList, "Cantrips", 1, 2, 0, wizard);
        Feature firstLevel = nestedSpellChoice(wizardList, "1st-level Spell", 1, 1, 1, wizard);
        firstLevel.setSpellAccess(SpellChoiceAccess.LIMITED);
        firstLevel.setSpellUses(1);
        firstLevel.setSpellRegainAt(RegainAt.LONG_REST);
        Feature castingAbility = new Feature();
        castingAbility.setName("Spellcasting Ability");
        castingAbility.setLevel(1);
        castingAbility.setKind(FeatureKind.CHOICE);
        castingAbility.setSelectionType(SelectionType.ABILITY);
        castingAbility.setAbilityPurpose(AbilityPurpose.SPELLCASTING);
        castingAbility.getSelectionAbilities().add(Ability.INT);
        castingAbility.getPickCounts().add(new FeaturePickCount(null, castingAbility, 1, 1));
        castingAbility.setParentFeature(wizardList);
        wizardList.getOptions().add(castingAbility);
        entityManager.persist(initiate);

        Spell fireBolt = wizardSpell("Spell Picks Fire Bolt", 0);
        Spell light = wizardSpell("Spell Picks Light", 0);
        Spell mageHand = wizardSpell("Spell Picks Mage Hand", 0);
        Spell shield = wizardSpell("Spell Picks Shield", 1);
        entityManager.persist(new SpellList(null, campaign.getId(), "Spell Picks Wizard list", List.of(wizard),
                List.of(fireBolt, light, mageHand, shield)));
        entityManager.flush();

        CharacterDraftDTO draft = new CharacterDraftDTO();
        draft.setName("Elaria");
        draft.setClasses(new ArrayList<>(List.of(classEntry(wizard.getId(), 4))));
        draft.setSpeciesId(highElf.getId());
        Map<Ability, Integer> scores = tens();
        scores.put(Ability.INT, 16);
        draft.setAbilities(scores);
        PickDraftDTO asiPick = new PickDraftDTO();
        asiPick.setFeatureId(asi.getId());
        asiPick.setOptionIds(List.of(featOption.getId()));
        draft.setPicks(List.of(asiPick, spellPicks(elfCantrip, fireBolt)));
        PickDraftDTO listPick = new PickDraftDTO();
        listPick.setFeatureId(spellList.getId());
        listPick.setOptionIds(List.of(wizardList.getId()));
        draft.setFeats(new ArrayList<>(List.of(featEntry(initiate.getId(), asiFeat.getId(), listPick,
                spellPicks(cantrips, light, mageHand), spellPicks(firstLevel, shield)))));

        ResponseEntity<?> response = service.create(campaign.getId(), player.getId(), draft);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long id = ((CharacterDTO) response.getBody()).getId();
        entityManager.flush();
        entityManager.clear();

        SpellbookDTO book = spellbookAssembler.assemble(characterRepository.findById(id).orElseThrow(), player);

        assertThat(book.getGranted())
                .extracting(GrantedSpellDTO::getSpellName, GrantedSpellDTO::getSourceName,
                        GrantedSpellDTO::getFeatureName, GrantedSpellDTO::getAccessType)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("Spell Picks Fire Bolt", "Spell Picks High Elf", "Cantrip",
                                SpellAccessType.PERMANENT),
                        org.assertj.core.groups.Tuple.tuple("Spell Picks Light", "Spell Picks Magic Initiate",
                                "Spell List", SpellAccessType.PERMANENT),
                        org.assertj.core.groups.Tuple.tuple("Spell Picks Mage Hand", "Spell Picks Magic Initiate",
                                "Spell List", SpellAccessType.PERMANENT),
                        org.assertj.core.groups.Tuple.tuple("Spell Picks Shield", "Spell Picks Magic Initiate",
                                "Spell List", SpellAccessType.LIMITED));
        // INT 16 (+3) at level 4 (proficiency bonus 2), for the species and the feat alike.
        assertThat(book.getGranted()).allSatisfy(row -> {
            assertThat(row.getAbility()).isEqualTo(Ability.INT);
            assertThat(row.getSaveDc()).isEqualTo(13);
            assertThat(row.getAttackBonus()).isEqualTo(5);
            assertThat(row.getSpellEffectId()).isNull();
        });
        GrantedSpellDTO elfRow = book.getGranted().get(0);
        assertThat(elfRow.getCharacterPickId()).isNotNull();
        assertThat(elfRow.getCharacterFeatPickId()).isNull();
        assertThat(elfRow.getFeatureId()).isEqualTo(elfCantrip.getId());
        GrantedSpellDTO shieldRow = book.getGranted().get(3);
        assertThat(shieldRow.getCharacterFeatPickId()).isNotNull();
        assertThat(shieldRow.getCharacterPickId()).isNull();
        assertThat(shieldRow.getFeatureId()).isEqualTo(firstLevel.getId());
        assertThat(shieldRow.getMaxUses()).isEqualTo(1);
        assertThat(shieldRow.getRegainAt()).isEqualTo(RegainAt.LONG_REST);
        assertThat(shieldRow.getUsed()).isNull();
        // Granted rows are no prepared rows and use no budget.
        assertThat(book.getPrepared()).isEmpty();
        assertThat(book.getClasses()).singleElement().satisfies(cls -> {
            assertThat(cls.getPreparedCantrips()).isZero();
            assertThat(cls.getPreparedSpells()).isZero();
        });
        entityManager.clear();

        UseStateRequestDTO spend = new UseStateRequestDTO();
        spend.setCharacterFeatPickId(shieldRow.getCharacterFeatPickId());
        spend.setUsed(1);
        assertThat(useStateService.setUseState(campaign.getId(), player.getId(), id, spend).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        entityManager.flush();
        entityManager.clear();

        SpellbookDTO spent = spellbookAssembler.assemble(characterRepository.findById(id).orElseThrow(), player);
        assertThat(spent.getGranted()).filteredOn(row -> row.getUsed() != null)
                .extracting(GrantedSpellDTO::getSpellName, GrantedSpellDTO::getUsed)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Spell Picks Shield", 1));
        entityManager.clear();

        RestRequestDTO longRest = new RestRequestDTO();
        longRest.setRestType(RegainAt.LONG_REST);
        ResponseEntity<?> rested = useStateService.rest(campaign.getId(), player.getId(), id, longRest);
        assertThat((Map<?, ?>) rested.getBody()).extracting(body -> body.get("cleared")).isEqualTo(1);
        entityManager.flush();
        entityManager.clear();

        SpellbookDTO afterRest = spellbookAssembler.assemble(characterRepository.findById(id).orElseThrow(), player);
        assertThat(afterRest.getGranted()).hasSize(4).allSatisfy(row -> assertThat(row.getUsed()).isNull());
    }

    // ---- character creation B3b: the spells a class entry chooses ----

    @Autowired
    private org.wolvitor.CharacterSheet.repos.CharacterSpellRepository characterSpellRepository;

    // A full caster with its own table rows (no SRD key, so a known caster):
    // `cantrips` cantrips and `spells` spells at each of the given levels.
    private CharacterClass caster(String name, Ability ability, int cantrips, int spells, int... levels) {
        CharacterClass cls = new CharacterClass(null, null, name, new ArrayList<>());
        cls.setHitDie(Die.D6);
        cls.setSpellcastingAbility(ability);
        cls.setCasterProgression(org.wolvitor.enums.CasterProgression.FULL);
        entityManager.persist(cls);
        for (int level : levels) {
            entityManager.persist(new org.wolvitor.CharacterSheet.entities.ClassSpellBudget(null, cls, level,
                    cantrips, spells));
        }
        return cls;
    }

    private Spell listedSpell(String name, int level, CharacterClass list) {
        Spell spell = wizardSpell(name, level);
        spell.getCastingClasses().add(list);
        return spell;
    }

    private static ClassEntryDraftDTO classEntry(Long classId, int level, Spell... spells) {
        ClassEntryDraftDTO entry = classEntry(classId, level);
        entry.setSpellIds(new ArrayList<>(java.util.Arrays.stream(spells).map(Spell::getId).toList()));
        return entry;
    }

    private Map<String, Long> rowIdsBySpellName(Long characterId) {
        Map<String, Long> ids = new java.util.TreeMap<>();
        characterSpellRepository.findByCharacterIdWithSpells(characterId)
                .forEach(row -> ids.put(row.getSpell().getName(), row.getId()));
        return ids;
    }

    // Create with spells, reload the editor data, swap one spell and lower
    // the wizard level so a stored spell is too high: it stays, and the
    // spellbook shows every chosen spell as prepared under its class.
    @Test
    void clericWizardChoosesSpells() {
        User player = entityManager.persist(new User(null, "Player", "player@native-chosen.invalid", null, null, true, null, null));
        Campaign campaign = entityManager.persist(new Campaign("Native Chosen", "code-native-ch",
                new ArrayList<>(List.of(player)), player, Collections.emptyList(),
                new SettingsEntity(null, "Native Chosen", false)));
        CharacterClass cleric = caster("Chosen Cleric", Ability.WIS, 3, 2, 1);
        CharacterClass wizard = caster("Chosen Wizard", Ability.INT, 3, 3, 1, 3);
        Species parent = entityManager.persist(new Species(null, null, null, "Chosen Parent"));
        Species dwarf = new Species(null, null, parent, "Chosen Dwarf");
        dwarf.getSizes().add(SizeEnum.MEDIUM);
        entityManager.persist(dwarf);
        parent.getSubspecies().add(dwarf);
        Spell guidance = listedSpell("Chosen Guidance", 0, cleric);
        Spell bless = listedSpell("Chosen Bless", 1, cleric);
        Spell cure = listedSpell("Chosen Cure Wounds", 1, cleric);
        Spell light = listedSpell("Chosen Light", 0, wizard);
        Spell shield = listedSpell("Chosen Shield", 1, wizard);
        Spell web = listedSpell("Chosen Web", 2, wizard);
        entityManager.flush();

        CharacterDraftDTO draft = new CharacterDraftDTO();
        draft.setName("Elaria");
        draft.setClasses(new ArrayList<>(List.of(classEntry(cleric.getId(), 1, bless, guidance),
                classEntry(wizard.getId(), 3, web, shield, light))));
        draft.setSpeciesId(dwarf.getId());
        draft.setAbilities(tens());
        ResponseEntity<?> response = service.create(campaign.getId(), player.getId(), draft);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long id = ((CharacterDTO) response.getBody()).getId();
        entityManager.flush();
        entityManager.clear();

        Map<String, Long> created = rowIdsBySpellName(id);
        assertThat(created).containsOnlyKeys("Chosen Bless", "Chosen Guidance", "Chosen Light", "Chosen Shield",
                "Chosen Web");
        // P8: by spell level, then name.
        CharacterEditorDTO editor = (CharacterEditorDTO) service.getForEdit(campaign.getId(), player.getId(), id).getBody();
        assertThat(editor.getClasses()).extracting(ClassEntryDraftDTO::getClassId)
                .containsExactly(cleric.getId(), wizard.getId());
        assertThat(editor.getClasses().get(0).getSpellIds()).containsExactly(guidance.getId(), bless.getId());
        assertThat(editor.getClasses().get(1).getSpellIds())
                .containsExactly(light.getId(), shield.getId(), web.getId());
        entityManager.clear();

        // Bless out, Cure Wounds in; wizard 3 -> 1 casts level 1 only, Web stays.
        draft.setClasses(new ArrayList<>(List.of(classEntry(cleric.getId(), 1, guidance, cure),
                classEntry(wizard.getId(), 1, light, shield, web))));
        assertThat(service.update(campaign.getId(), player.getId(), id, draft).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        entityManager.flush();
        entityManager.clear();

        Map<String, Long> updated = rowIdsBySpellName(id);
        assertThat(updated).containsOnlyKeys("Chosen Cure Wounds", "Chosen Guidance", "Chosen Light",
                "Chosen Shield", "Chosen Web");
        for (String kept : List.of("Chosen Guidance", "Chosen Light", "Chosen Shield", "Chosen Web")) {
            assertThat(updated.get(kept)).isEqualTo(created.get(kept));
        }
        entityManager.clear();

        SpellbookDTO book = spellbookAssembler.assemble(characterRepository.findById(id).orElseThrow(), player);
        assertThat(book.getPrepared())
                .extracting(row -> row.getSpell().getName(), row -> row.getClassName(), row -> row.isPrepared())
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("Chosen Guidance", "Chosen Cleric", true),
                        org.assertj.core.groups.Tuple.tuple("Chosen Cure Wounds", "Chosen Cleric", true),
                        org.assertj.core.groups.Tuple.tuple("Chosen Light", "Chosen Wizard", true),
                        org.assertj.core.groups.Tuple.tuple("Chosen Shield", "Chosen Wizard", true),
                        org.assertj.core.groups.Tuple.tuple("Chosen Web", "Chosen Wizard", true));
        assertThat(book.getClasses())
                .extracting(cls -> cls.getClassName(), cls -> cls.getPreparedCantrips(), cls -> cls.getPreparedSpells())
                .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("Chosen Cleric", 1, 1),
                        org.assertj.core.groups.Tuple.tuple("Chosen Wizard", 1, 2));
    }

    // Check 6 on real transactions (see newFeatWithUnmetPrerequisiteStoresNothing):
    // one spell too many is a 400 and nothing of the draft is stored -- not the
    // changed name, not the changed score, no spell row; on create, no character.
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void tooManySpellsStoresNothing() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        List<Runnable> cleanup = new ArrayList<>();
        try {
            User player = tx.execute(s -> entityManager.persist(
                    new User(null, "Player", "player@native-too-many.invalid", null, null, true, null, null)));
            cleanup.add(() -> entityManager.remove(entityManager.find(User.class, player.getId())));
            Campaign campaign = tx.execute(s -> entityManager.persist(new Campaign("Native Too Many",
                    "code-native-tm", new ArrayList<>(List.of(entityManager.find(User.class, player.getId()))),
                    entityManager.find(User.class, player.getId()), Collections.emptyList(),
                    new SettingsEntity(null, "Native Too Many", false))));
            cleanup.add(() -> entityManager.remove(entityManager.find(Campaign.class, campaign.getId())));
            // Two spells at level 1; the cantrip number is unknown.
            CharacterClass wizard = tx.execute(s -> {
                CharacterClass cls = new CharacterClass(null, campaign.getId(), "Too Many Wizard", new ArrayList<>());
                cls.setHitDie(Die.D6);
                cls.setSpellcastingAbility(Ability.INT);
                cls.setCasterProgression(org.wolvitor.enums.CasterProgression.FULL);
                return entityManager.persist(cls);
            });
            cleanup.add(() -> entityManager.remove(entityManager.find(CharacterClass.class, wizard.getId())));
            Long budgetId = tx.execute(s -> entityManager.persist(
                    new org.wolvitor.CharacterSheet.entities.ClassSpellBudget(null,
                            entityManager.find(CharacterClass.class, wizard.getId()), 1, null, 2)).getId());
            cleanup.add(() -> entityManager.remove(entityManager.find(
                    org.wolvitor.CharacterSheet.entities.ClassSpellBudget.class, budgetId)));
            List<Spell> spells = new ArrayList<>();
            for (String name : List.of("Too Many Alarm", "Too Many Shield", "Too Many Sleep")) {
                Spell spell = tx.execute(s -> {
                    Spell created = new Spell(null, null, name, 1, SpellSchool.EVOCATION,
                            CastingTime.ACTION, 1, RangeType.RANGED, 30, AreaOfEffectShape.NONE, null, null, true,
                            false, false, null, false, false, 0, DurationUnit.INSTANTANEOUS, "A spell.", "");
                    created.getCastingClasses().add(entityManager.find(CharacterClass.class, wizard.getId()));
                    return entityManager.persist(created);
                });
                cleanup.add(() -> entityManager.remove(entityManager.find(Spell.class, spell.getId())));
                spells.add(spell);
            }
            Species human = tx.execute(s -> entityManager.persist(variantHuman("Too Many", campaign.getId())));
            cleanup.add(() -> entityManager.remove(entityManager.find(Species.class, human.getId())));

            CharacterDraftDTO draft = new CharacterDraftDTO();
            draft.setName("Thorin");
            draft.setClasses(new ArrayList<>(List.of(classEntry(wizard.getId(), 1, spells.get(0), spells.get(1)))));
            draft.setSpeciesId(human.getId());
            draft.setAbilities(tens());
            ResponseEntity<?> created = service.create(campaign.getId(), player.getId(), draft);
            assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            Long id = ((CharacterDTO) created.getBody()).getId();
            cleanup.add(() -> entityManager.remove(entityManager.find(Character.class, id)));
            cleanup.add(() -> characterSpellRepository.deleteAll(characterSpellRepository.findByCharacter_Id(id)));
            Map<String, Long> before = tx.execute(s -> rowIdsBySpellName(id));
            assertThat(before).containsOnlyKeys("Too Many Alarm", "Too Many Shield");

            draft.setName("Changed");
            draft.getAbilities().put(Ability.CON, 14);
            draft.setClasses(new ArrayList<>(List.of(classEntry(wizard.getId(), 1, spells.toArray(new Spell[0])))));
            ResponseEntity<?> response = service.update(campaign.getId(), player.getId(), id, draft);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            @SuppressWarnings("unchecked")
            List<DraftFieldErrorDTO> errors = (List<DraftFieldErrorDTO>) ((Map<?, ?>) response.getBody()).get("fieldErrors");
            assertThat(errors).singleElement().satisfies(e -> {
                assertThat(e.getTab()).isEqualTo("SPELLS");
                assertThat(e.getField()).isEqualTo("classes[0].spells");
                assertThat(e.getMessage()).isEqualTo("Too many spells: 3 of 2.");
            });
            tx.executeWithoutResult(s -> {
                Character reloaded = characterRepository.findById(id).orElseThrow();
                assertThat(reloaded.getName()).isEqualTo("Thorin");
                assertThat(reloaded.getConstitution()).isEqualTo(10);
                assertThat(rowIdsBySpellName(id)).isEqualTo(before);
            });

            long charactersBefore = tx.execute(s -> characterRepository.count());
            assertThat(service.create(campaign.getId(), player.getId(), draft).getStatusCode())
                    .isEqualTo(HttpStatus.BAD_REQUEST);
            long charactersAfter = tx.execute(s -> characterRepository.count());
            assertThat(charactersAfter).isEqualTo(charactersBefore);
        } finally {
            Collections.reverse(cleanup);
            cleanup.forEach(step -> tx.executeWithoutResult(s -> step.run()));
        }
    }

    private SkillDefinition skill(String name, Ability main) {
        SkillDefinition def = new SkillDefinition();
        def.setName(name);
        def.setMainAbility(main);
        def.getViews().add(CharacterSheetView.EXPLORATION);
        return entityManager.persist(def);
    }

    // ---- Part C2: a background's items on the real schema. The partial stack
    // index (V11, narrowed by V44) exists only here, not on H2. ---------------

    @Autowired
    private org.wolvitor.Inventory.services.CharacterInventoryService inventoryService;
    @Autowired
    private org.wolvitor.Inventory.repos.InventoryItemRepository inventoryItemRepository;

    private record BackgroundWorld(User player, Campaign campaign, CharacterDraftDTO draft,
                                   org.wolvitor.Classes.entities.Background acolyte,
                                   org.wolvitor.Classes.entities.Background sage,
                                   org.wolvitor.common.entitites.CatalogItem pouch,
                                   org.wolvitor.common.entitites.CatalogItem incense) {
    }

    private org.wolvitor.common.entitites.CatalogItem backgroundItem(String name) {
        return entityManager.persist(new org.wolvitor.common.entitites.CatalogItem(null, name, null,
                org.wolvitor.enums.ItemType.GEAR, org.wolvitor.enums.Rarity.COMMON, 1.0));
    }

    private static org.wolvitor.Classes.entities.Background backgroundWith(String name, int gold, int incenseCount,
            org.wolvitor.common.entitites.CatalogItem pouch, org.wolvitor.common.entitites.CatalogItem incense) {
        org.wolvitor.Classes.entities.Background background = new org.wolvitor.Classes.entities.Background();
        background.setName(name);
        background.setGold(gold);
        org.wolvitor.Classes.entities.BackgroundEquipment pouchRow = new org.wolvitor.Classes.entities.BackgroundEquipment();
        pouchRow.setBackground(background);
        pouchRow.setPosition(0);
        pouchRow.getItems().add(pouch);
        background.getEquipment().add(pouchRow);
        org.wolvitor.Classes.entities.BackgroundEquipment incenseRow = new org.wolvitor.Classes.entities.BackgroundEquipment();
        incenseRow.setBackground(background);
        incenseRow.setPosition(1);
        incenseRow.setQuantity(incenseCount);
        incenseRow.getItems().add(incense);
        background.getEquipment().add(incenseRow);
        return background;
    }

    private BackgroundWorld backgroundWorld(String key) {
        User player = entityManager.persist(new User(null, "Player", "player@" + key + ".invalid", null, null, true, null, null));
        Campaign campaign = entityManager.persist(new Campaign(key, "code-" + key,
                new ArrayList<>(List.of(player)), player, Collections.emptyList(), new SettingsEntity(null, key, false)));
        CharacterClass fighter = new CharacterClass(null, null, key + " Fighter", new ArrayList<>());
        fighter.setHitDie(Die.D10);
        entityManager.persist(fighter);
        Species parent = entityManager.persist(new Species(null, null, null, key + " Parent"));
        Species dwarf = new Species(null, null, parent, key + " Dwarf");
        dwarf.getSizes().add(SizeEnum.MEDIUM);
        entityManager.persist(dwarf);
        parent.getSubspecies().add(dwarf);
        org.wolvitor.common.entitites.CatalogItem pouch = backgroundItem(key + " Pouch");
        org.wolvitor.common.entitites.CatalogItem incense = backgroundItem(key + " Incense");
        org.wolvitor.Classes.entities.Background acolyte = backgroundWith(key + " Acolyte", 15, 5, pouch, incense);
        entityManager.persist(acolyte);
        // The Sage gives the same items: the old rows and the new ones meet on a switch.
        org.wolvitor.Classes.entities.Background sage = backgroundWith(key + " Sage", 10, 1, pouch, incense);
        entityManager.persist(sage);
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
        draft.setSpellPicks(true);
        return new BackgroundWorld(player, campaign, draft, acolyte, sage, pouch, incense);
    }

    private static org.wolvitor.dtos.CharacterSheet.BackgroundDraftDTO backgroundDraft(BackgroundWorld world,
            org.wolvitor.Classes.entities.Background background) {
        org.wolvitor.dtos.CharacterSheet.BackgroundDraftDTO dto = new org.wolvitor.dtos.CharacterSheet.BackgroundDraftDTO();
        dto.setBackgroundId(background == null ? null : background.getId());
        if (background != null) {
            dto.setEquipmentItemIds(new ArrayList<>(List.of(world.pouch().getId(), world.incense().getId())));
        }
        return dto;
    }

    private Long createWithBackground(BackgroundWorld world, org.wolvitor.Classes.entities.Background background) {
        world.draft().setBackground(background == null ? null : backgroundDraft(world, background));
        ResponseEntity<?> response = service.create(world.campaign().getId(), world.player().getId(), world.draft());
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        entityManager.flush();
        entityManager.clear();
        return ((CharacterDTO) response.getBody()).getId();
    }

    private void saveBackground(BackgroundWorld world, Long id, org.wolvitor.Classes.entities.Background background) {
        world.draft().setBackground(backgroundDraft(world, background));
        assertThat(service.update(world.campaign().getId(), world.player().getId(), id, world.draft()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        entityManager.flush();
        entityManager.clear();
    }

    private void buy(BackgroundWorld world, Long id, org.wolvitor.common.entitites.CatalogItem item, int quantity) {
        assertThat(inventoryService.addItem(world.campaign().getId(), world.player().getId(), id,
                new org.wolvitor.dtos.Inventory.AddInventoryItemRequestDTO(item.getId(), quantity)).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        entityManager.flush();
        entityManager.clear();
    }

    private List<org.assertj.core.groups.Tuple> holdings(Long id) {
        return inventoryItemRepository.findByCharacterIdOrderByIdAsc(id).stream()
                .map(row -> org.assertj.core.groups.Tuple.tuple(row.getCatalogItem().getId(), row.getQuantity(), row.isFromBackground()))
                .toList();
    }

    private static org.assertj.core.groups.Tuple held(org.wolvitor.common.entitites.CatalogItem item, int quantity, boolean flagged) {
        return org.assertj.core.groups.Tuple.tuple(item.getId(), quantity, flagged);
    }

    @Test
    void boughtItemsSurviveASwitch() {
        BackgroundWorld world = backgroundWorld("bought-survive");
        Long id = createWithBackground(world, null);
        buy(world, id, world.pouch(), 3);

        // The bought stack and the background's row of one item, side by side.
        saveBackground(world, id, world.acolyte());
        assertThat(holdings(id)).containsExactlyInAnyOrder(held(world.pouch(), 3, false),
                held(world.pouch(), 1, true), held(world.incense(), 5, true));

        // A switch to a background giving the same items: only the flagged rows go.
        saveBackground(world, id, world.sage());
        assertThat(holdings(id)).containsExactlyInAnyOrder(held(world.pouch(), 3, false),
                held(world.pouch(), 1, true), held(world.incense(), 1, true));

        saveBackground(world, id, null);
        assertThat(holdings(id)).containsExactly(held(world.pouch(), 3, false));
    }

    @Test
    void addingAnItemNeverJoinsABackgroundRow() {
        BackgroundWorld world = backgroundWorld("adding-stacks");
        Long id = createWithBackground(world, world.acolyte());

        // No bought stack yet: a new unflagged one beside the background's row ...
        buy(world, id, world.pouch(), 2);
        assertThat(holdings(id)).containsExactlyInAnyOrder(held(world.pouch(), 1, true),
                held(world.pouch(), 2, false), held(world.incense(), 5, true));

        // ... and the next purchase stacks on the bought row.
        buy(world, id, world.pouch(), 1);
        assertThat(holdings(id)).containsExactlyInAnyOrder(held(world.pouch(), 1, true),
                held(world.pouch(), 3, false), held(world.incense(), 5, true));
    }

    @Test
    void aBackgroundRoundTrip() {
        BackgroundWorld world = backgroundWorld("background-round-trip");
        Long id = createWithBackground(world, world.acolyte());
        assertThat(characterRepository.findById(id).orElseThrow().getGold()).isEqualTo(15);

        ResponseEntity<?> editor = service.getForEdit(world.campaign().getId(), world.player().getId(), id);
        assertThat(((CharacterEditorDTO) editor.getBody()).getBackground().getBackgroundId())
                .isEqualTo(world.acolyte().getId());
        entityManager.clear();

        buy(world, id, world.pouch(), 1);
        saveBackground(world, id, world.sage());
        Character switched = characterRepository.findById(id).orElseThrow();
        assertThat(switched.getBackground()).isEqualTo(world.sage().getName());
        assertThat(switched.getGold()).isEqualTo(25);
        assertThat(holdings(id)).hasSize(3);
        entityManager.clear();

        saveBackground(world, id, null);
        Character cleared = characterRepository.findById(id).orElseThrow();
        assertThat(cleared.getLinkedBackground()).isNull();
        assertThat(cleared.getBackground()).isNull();
        assertThat(cleared.getGold()).isEqualTo(25);
        assertThat(holdings(id)).containsExactly(held(world.pouch(), 1, false));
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
