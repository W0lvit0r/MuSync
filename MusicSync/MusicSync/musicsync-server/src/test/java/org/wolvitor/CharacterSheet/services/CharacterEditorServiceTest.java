package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.derived.SheetFixtures;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.FeatureRoot;
import org.wolvitor.Classes.entities.FeatureSelectionValue;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.ProficiencyEffect;
import org.wolvitor.dtos.CharacterSheet.PickDraftDTO;
import org.wolvitor.CharacterSheet.entities.CharacterUseState;
import org.wolvitor.Classes.entities.FeatPrerequisite;
import org.wolvitor.dtos.CharacterSheet.EditorFeatDTO;
import org.wolvitor.dtos.CharacterSheet.FeatDraftDTO;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.FeatPrerequisiteType;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.repos.CharacterSpellRepository;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.CharacterSheet.utils.CharacterDtoAssembler;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.services.SpeciesCatalog;
import org.wolvitor.Classes.services.SpeciesLinker;
import org.wolvitor.Classes.services.SubclassCatalog;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.Modifications.entities.CharacterValueModification;
import org.wolvitor.Modifications.entities.Modification;
import org.wolvitor.Modifications.entities.SavingThrowModification;
import org.wolvitor.Modifications.entities.SenseModification;
import org.wolvitor.Modifications.entities.SkillModification;
import org.wolvitor.Modifications.entities.SpeedModification;
import org.wolvitor.CharacterSheet.entities.CharacterBackgroundReplacement;
import org.wolvitor.dtos.CharacterSheet.BackgroundDraftDTO;
import org.wolvitor.dtos.CharacterSheet.BackgroundReplacementDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterEditorDTO;
import org.wolvitor.dtos.CharacterSheet.FeatScoreIncreaseDTO;
import org.wolvitor.dtos.CharacterSheet.ImportAdjustmentRowDTO;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ModificationOrigin;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SpeedType;
import org.wolvitor.dtos.CharacterSheet.CharacterDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterDraftDTO;
import org.wolvitor.dtos.CharacterSheet.ClassEntryDraftDTO;
import org.wolvitor.dtos.CharacterSheet.DraftFieldErrorDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.AlignmentEnum;
import org.wolvitor.enums.CharacterSheetView;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.SizeEnum;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({CharacterEditorService.class, org.wolvitor.Inventory.services.CharacterInventoryService.class, CharacterDraftValidator.class, CharacterPickValidator.class, SubclassCatalog.class,
        org.wolvitor.Classes.services.BackgroundCatalog.class,
        CharacterFeatValidator.class, org.wolvitor.Classes.services.FeatCatalog.class, SpeciesCatalog.class, SpeciesLinker.class, CharacterDtoAssembler.class, SheetCalculator.class,
        SpellChoiceRules.class, org.wolvitor.Spells.services.ClassSpellLists.class,
        // B3b: the validator asks ClassSpellRules about a draft entry's spells.
        ClassSpellRules.class, SpellBudgetCalculator.class, SpellSlotCalculator.class, CasterProgressionResolver.class})
class CharacterEditorServiceTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private CharacterEditorService service;
    @Autowired
    private CharacterRepository characterRepository;
    @Autowired
    private SheetCalculator calculator;

    private User dm;
    private User player;
    private User outsider;
    private Campaign campaign;
    private CharacterClass fighter;
    private CharacterClass wizard;
    private Subclass champion;
    private Species hillDwarf;

    @BeforeEach
    void seed() {
        dm = entityManager.persist(new User(null, "DM", "dm@editor-service.invalid", null, null, true, null, null));
        player = entityManager.persist(new User(null, "Player", "player@editor-service.invalid", null, null, true, null, null));
        outsider = entityManager.persist(new User(null, "Out", "out@editor-service.invalid", null, null, true, null, null));
        campaign = entityManager.persist(new Campaign("Editor", "code-editor",
                new ArrayList<>(List.of(dm, player)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Editor", false)));

        fighter = persistClass("Fighter");
        persistFeature(fighter, "Martial Archetype", 3, FeatureKind.SUBCLASS_SELECTION);
        champion = entityManager.persist(new Subclass(null, fighter, null, "Champion"));
        wizard = persistClass("Wizard");
        persistFeature(wizard, "Arcane Tradition", 2, FeatureKind.SUBCLASS_SELECTION);

        hillDwarf = persistSpecies("Hill Dwarf", Set.of(SizeEnum.MEDIUM), Set.of());
        entityManager.flush();
    }

    private CharacterClass persistClass(String name) {
        CharacterClass cls = new CharacterClass(null, null, name, new ArrayList<>());
        cls.setHitDie(Die.D10);
        entityManager.persist(cls);
        return cls;
    }

    private void persistFeature(CharacterClass cls, String name, int level, FeatureKind kind) {
        Feature feature = new Feature();
        feature.setName(name);
        feature.setLevel(level);
        feature.setKind(kind);
        feature.setCharacterClass(cls);
        cls.getFeatures().add(feature);
        entityManager.persist(feature);
    }

    private Species persistSpecies(String name, Set<SizeEnum> sizes, Set<Ability> casting) {
        Species parent = entityManager.persist(new Species(null, null, null, name + " Parent"));
        Species leaf = new Species(null, null, parent, name);
        leaf.getSizes().addAll(sizes);
        leaf.getSpellcastingAbilities().addAll(casting);
        entityManager.persist(leaf);
        parent.getSubspecies().add(leaf);
        return leaf;
    }

    private SkillDefinition persistSkill(String name, Ability main, Set<CharacterSheetView> views) {
        SkillDefinition def = new SkillDefinition();
        def.setName(name);
        def.setMainAbility(main);
        def.getViews().addAll(views);
        return entityManager.persist(def);
    }

    private static ClassEntryDraftDTO entry(Long classId, Integer level, Long subclassId) {
        ClassEntryDraftDTO e = new ClassEntryDraftDTO();
        e.setClassId(classId);
        e.setLevel(level);
        e.setSubclassId(subclassId);
        return e;
    }

    private CharacterDraftDTO valid() {
        CharacterDraftDTO draft = new CharacterDraftDTO();
        draft.setName("  Thorin  ");
        draft.setAge("195");
        draft.setFaith("Moradin");
        draft.setHair("Black");
        draft.setSkin("Tan");
        draft.setEyes("Brown");
        draft.setHeight("4'5\"");
        draft.setWeight("150 lb");
        draft.setGender("Male");
        draft.setAlignment(AlignmentEnum.LAWFUL_GOOD);
        draft.setClasses(new ArrayList<>(List.of(entry(fighter.getId(), 3, champion.getId()))));
        draft.setSpeciesId(hillDwarf.getId());
        Map<Ability, Integer> scores = new EnumMap<>(Ability.class);
        int score = 10;
        for (Ability ability : Ability.values()) {
            scores.put(ability, score++);
        }
        draft.setAbilities(scores);
        // A current client: its picks replace the stored ones, spell picks included.
        draft.setSpellPicks(true);
        return draft;
    }

    private Character created(CharacterDraftDTO draft) {
        ResponseEntity<?> response = service.create(campaign.getId(), player.getId(), draft);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        entityManager.flush();
        entityManager.clear();
        Long id = ((CharacterDTO) response.getBody()).getId();
        return characterRepository.findById(id).orElseThrow();
    }

    @Test
    void memberCreatesACharacterOwnedByThemselves() {
        Character saved = created(valid());

        assertThat(saved.getOwnerId()).isEqualTo(player.getId());
        assertThat(saved.getCampaignId()).isEqualTo(campaign.getId());
        assertThat(saved.getName()).isEqualTo("Thorin");
        assertThat(saved.getAge()).isEqualTo("195");
        assertThat(saved.getFaith()).isEqualTo("Moradin");
        assertThat(saved.getHair()).isEqualTo("Black");
        assertThat(saved.getSkin()).isEqualTo("Tan");
        assertThat(saved.getEyes()).isEqualTo("Brown");
        assertThat(saved.getHeight()).isEqualTo("4'5\"");
        assertThat(saved.getWeight()).isEqualTo("150 lb");
        assertThat(saved.getGender()).isEqualTo("Male");
        assertThat(saved.getAlignment()).isEqualTo(AlignmentEnum.LAWFUL_GOOD);
        assertThat(saved.getStrength()).isEqualTo(10);
        assertThat(saved.getDexterity()).isEqualTo(11);
        assertThat(saved.getConstitution()).isEqualTo(12);
        assertThat(saved.getIntelligence()).isEqualTo(13);
        assertThat(saved.getWisdom()).isEqualTo(14);
        assertThat(saved.getCharisma()).isEqualTo(15);
        assertThat(saved.getSpecies()).isEqualTo("Hill Dwarf");
    }

    @Test
    void nonMemberIs403() {
        entityManager.flush();
        ResponseEntity<?> response = service.create(campaign.getId(), outsider.getId(), valid());
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "only members of this campaign can create characters"));
        assertThat(characterRepository.count()).isZero();
    }

    @Test
    void unknownCampaignIs404() {
        assertThat(service.create(999_999L, player.getId(), valid()).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void invalidDraftIs400WithFieldErrors() {
        CharacterDraftDTO draft = valid();
        draft.setName(" ");
        entityManager.flush();

        ResponseEntity<?> response = service.create(campaign.getId(), player.getId(), draft);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Map<?, ?> body = (Map<?, ?>) response.getBody();
        @SuppressWarnings("unchecked")
        List<DraftFieldErrorDTO> errors = (List<DraftFieldErrorDTO>) body.get("fieldErrors");
        assertThat(errors).singleElement().satisfies(e -> {
            assertThat(e.getTab()).isEqualTo("GENERAL");
            assertThat(e.getField()).isEqualTo("name");
        });
        assertThat(characterRepository.count()).isZero();
    }

    @Test
    void classEntriesKeepOrderAndFirstClass() {
        CharacterDraftDTO draft = valid();
        draft.setClasses(new ArrayList<>(List.of(
                entry(fighter.getId(), 3, champion.getId()),
                entry(wizard.getId(), 2, null))));

        Character saved = created(draft);

        List<Class> classes = saved.getClasses();
        assertThat(classes).hasSize(2);
        Class first = classes.stream().filter(Class::isFirstClass).findFirst().orElseThrow();
        assertThat(classes.stream().filter(Class::isFirstClass)).hasSize(1);
        assertThat(first.getName()).isEqualTo("Fighter");
        assertThat(first.getLinkedClass().getId()).isEqualTo(fighter.getId());
        assertThat(first.getLinkedSubclass().getId()).isEqualTo(champion.getId());
        assertThat(first.getSubclassName()).isEqualTo("Champion");
        assertThat(first.getLevel()).isEqualTo(3);
        Class second = classes.stream().filter(c -> !c.isFirstClass()).findFirst().orElseThrow();
        assertThat(second.getName()).isEqualTo("Wizard");
        assertThat(second.getLinkedClass().getId()).isEqualTo(wizard.getId());
        assertThat(second.getLinkedSubclass()).isNull();
        assertThat(second.getLevel()).isEqualTo(2);
    }

    @Test
    void speciesIsLinkedThroughTheLinker() {
        Species gnome = persistSpecies("Forest Gnome", Set.of(SizeEnum.SMALL), Set.of(Ability.INT, Ability.WIS));
        entityManager.flush();
        CharacterDraftDTO draft = valid();
        draft.setSpeciesId(gnome.getId());   // WIS 14 beats INT 13

        Character saved = created(draft);

        assertThat(saved.getLinkedSpecies().getId()).isEqualTo(gnome.getId());
        assertThat(saved.getSpeciesSpellcastingAbility()).isEqualTo(Ability.WIS);
    }

    @Test
    void singleSizeSpeciesSetsSizeAutomatically() {
        assertThat(created(valid()).getSize()).isEqualTo(SizeEnum.MEDIUM);
    }

    @Test
    void multiSizeUsesTheDraftSize() {
        Species human = persistSpecies("Variant Human", Set.of(SizeEnum.SMALL, SizeEnum.MEDIUM), Set.of());
        entityManager.flush();
        CharacterDraftDTO draft = valid();
        draft.setSpeciesId(human.getId());
        draft.setSize(SizeEnum.SMALL);

        assertThat(created(draft).getSize()).isEqualTo(SizeEnum.SMALL);
    }

    @Test
    void standardSkillRowsAreCreated() {
        persistSkill("Athletics", Ability.STR, Set.of(CharacterSheetView.COMBAT));
        persistSkill("Stealth", Ability.DEX, Set.of(CharacterSheetView.EXPLORATION, CharacterSheetView.COMBAT));
        persistSkill("Custom Thing", Ability.INT, Set.of());
        entityManager.flush();

        Character saved = created(valid());

        assertThat(saved.getSkills()).extracting(s -> s.getSkillDefinition().getName())
                .containsExactlyInAnyOrder("Athletics", "Stealth");
        for (CharacterSkill skill : saved.getSkills()) {
            assertThat(skill.getProficiency()).isEqualTo(ProficencyLevel.NONE);
            assertThat(skill.getGoverningAbility()).isEqualTo(skill.getSkillDefinition().getMainAbility());
            assertThat(skill.isDisadvantage()).isFalse();
        }
    }

    @Test
    void noSnapshotValuesAndNoAdjustments() {
        Character saved = created(valid());

        assertThat(saved.getProficiencyBonus()).isNull();
        assertThat(saved.getMaxHp()).isNull();
        assertThat(saved.getArmorClass()).isNull();
        assertThat(saved.getInitiative()).isNull();
        assertThat(saved.getPassivePerception()).isNull();
        assertThat(saved.getSavingThrowStrength()).isNull();
        assertThat(saved.getSavingThrowDexterity()).isNull();
        assertThat(saved.getSavingThrowConstitution()).isNull();
        assertThat(saved.getSavingThrowIntelligence()).isNull();
        assertThat(saved.getSavingThrowWisdom()).isNull();
        assertThat(saved.getSavingThrowCharisma()).isNull();
        assertThat(saved.getValueModifications()).isEmpty();
        assertThat(saved.getSavingThrowModifications()).isEmpty();
        assertThat(saved.getSkills()).allSatisfy(s -> assertThat(s.getModifications()).isEmpty());
    }

    @Test
    void responseIsTheDerivedSheet() {
        CharacterDraftDTO draft = valid();
        draft.getClasses().set(0, entry(fighter.getId(), 5, null));

        ResponseEntity<?> response = service.create(campaign.getId(), player.getId(), draft);

        CharacterDTO dto = (CharacterDTO) response.getBody();
        assertThat(dto.getProficiencyBonus().getValue()).isEqualTo(3);
        assertThat(dto.getMaxHp()).isNotNull();
        assertThat(dto.getOwnerId()).isEqualTo(player.getId());
    }

    @Test
    void reconcileKeepsLinkedEntriesThatStayAndNeverRemovesUnlinkedOnes() {
        Character character = new Character();
        character.setCampaignId(campaign.getId());
        character.setOwnerId(player.getId());
        Class keep = new Class();
        keep.setCharacter(character);
        keep.setLinkedClass(fighter);
        keep.setName("Fighter");
        keep.setLevel(1);
        keep.setFirstClass(false);
        Class dropped = new Class();
        dropped.setCharacter(character);
        dropped.setLinkedClass(wizard);
        dropped.setName("Wizard");
        dropped.setLevel(1);
        Class unlinked = new Class();
        unlinked.setCharacter(character);
        unlinked.setName("Artificer");
        unlinked.setLevel(2);
        unlinked.setFirstClass(true);
        character.getClasses().addAll(List.of(keep, dropped, unlinked));

        CharacterDraftDTO draft = valid();
        draft.getClasses().set(0, entry(fighter.getId(), 4, null));
        service.applyDraft(character, draft, campaign.getId());

        assertThat(character.getClasses()).containsExactlyInAnyOrder(keep, unlinked);
        assertThat(keep.getLevel()).isEqualTo(4);
        assertThat(keep.isFirstClass()).isTrue();
        assertThat(unlinked.isFirstClass()).isFalse();
    }

    @Test
    void switchingToAMediumOnlySpeciesSetsSizeWithoutFlaggingReview() {
        Character character = new Character();
        character.setCampaignId(campaign.getId());
        character.setOwnerId(player.getId());
        character.setSize(SizeEnum.SMALL);
        entityManager.persist(character);
        entityManager.flush();

        service.applyDraft(character, valid(), campaign.getId());

        assertThat(character.getSize()).isEqualTo(SizeEnum.MEDIUM);
        assertThat(character.isManualReview()).isFalse();
        assertThat(character.getManualReviewReason()).isNull();
    }

    // ---- Task 4: load for edit, update, delete an adjustment ----

    private static <M extends Modification> M row(M m, int value, String label, ModificationOrigin origin) {
        m.setType(ModificationType.BONUS);
        m.setOrigin(origin);
        m.setValue(value);
        m.setLabel(label);
        return m;
    }

    private Long editorId;

    // A created character flagged imported, with one row of every adjustment
    // kind, plus one player-made MANUAL row on the same character.
    private Character importedCharacter() {
        persistSkill("Stealth", Ability.DEX, Set.of(CharacterSheetView.EXPLORATION));
        entityManager.flush();
        Character c = created(valid());
        c.setImported(true);
        CharacterValueModification ac = row(new CharacterValueModification(), 11, ImportAdjustmentService.LABEL, ModificationOrigin.MANUAL);
        ac.setCharacter(c);
        ac.setSlot(AdjustableValue.ARMOR_CLASS);
        c.getValueModifications().add(ac);
        CharacterValueModification mine = row(new CharacterValueModification(), 2, "Ring", ModificationOrigin.MANUAL);
        mine.setCharacter(c);
        mine.setSlot(AdjustableValue.ARMOR_CLASS);
        c.getValueModifications().add(mine);
        SavingThrowModification save = row(new SavingThrowModification(), 3, ImportAdjustmentService.LABEL, ModificationOrigin.MANUAL);
        save.setCharacter(c);
        save.setAbility(Ability.WIS);
        c.getSavingThrowModifications().add(save);
        CharacterSkill stealth = c.getSkills().iterator().next();
        SkillModification sm = row(new SkillModification(), -1, ImportAdjustmentService.LABEL, ModificationOrigin.MANUAL);
        sm.setCharacterSkill(stealth);
        stealth.getModifications().add(sm);
        SpeedEntry speed = new SpeedEntry();
        speed.setCharacter(c);
        speed.setType(SpeedType.WALKING);
        speed.setBaseValue(25);
        SpeedModification spm = row(new SpeedModification(), 5, ImportAdjustmentService.LABEL, ModificationOrigin.MANUAL);
        spm.setSpeedEntry(speed);
        speed.getModifications().add(spm);
        c.getSpeeds().add(speed);
        SenseEntry sense = new SenseEntry();
        sense.setCharacter(c);
        sense.setType(SenseType.DARKVISION);
        sense.setBaseValue(60);
        SenseModification sem = row(new SenseModification(), 10, ImportAdjustmentService.LABEL, ModificationOrigin.MANUAL);
        sem.setSenseEntry(sense);
        sense.getModifications().add(sem);
        c.getSenses().add(sense);
        entityManager.persist(c);
        entityManager.flush();
        entityManager.clear();
        editorId = c.getId();
        return characterRepository.findById(c.getId()).orElseThrow();
    }

    private CharacterEditorDTO load(Long userId, Long characterId) {
        ResponseEntity<?> response = service.getForEdit(campaign.getId(), userId, characterId);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return (CharacterEditorDTO) response.getBody();
    }

    @Test
    void getForEditReturnsStoredInputs() {
        CharacterDraftDTO draft = valid();
        draft.setClasses(new ArrayList<>(List.of(entry(wizard.getId(), 2, null),
                entry(fighter.getId(), 3, champion.getId()))));
        Character saved = created(draft);

        CharacterEditorDTO dto = load(player.getId(), saved.getId());

        assertThat(dto.getId()).isEqualTo(saved.getId());
        assertThat(dto.getCampaignId()).isEqualTo(campaign.getId());
        assertThat(dto.getOwnerId()).isEqualTo(player.getId());
        assertThat(dto.getName()).isEqualTo("Thorin");
        assertThat(dto.getAge()).isEqualTo("195");
        assertThat(dto.getFaith()).isEqualTo("Moradin");
        assertThat(dto.getHair()).isEqualTo("Black");
        assertThat(dto.getSkin()).isEqualTo("Tan");
        assertThat(dto.getEyes()).isEqualTo("Brown");
        assertThat(dto.getHeight()).isEqualTo("4'5\"");
        assertThat(dto.getWeight()).isEqualTo("150 lb");
        assertThat(dto.getGender()).isEqualTo("Male");
        assertThat(dto.getAlignment()).isEqualTo(AlignmentEnum.LAWFUL_GOOD);
        assertThat(dto.getAbilities()).containsEntry(Ability.STR, 10).containsEntry(Ability.CHA, 15);
        assertThat(dto.getClasses()).hasSize(2);
        assertThat(dto.getClasses().get(0).getClassId()).isEqualTo(wizard.getId());
        assertThat(dto.getClasses().get(0).getLevel()).isEqualTo(2);
        assertThat(dto.getClasses().get(0).getSubclassId()).isNull();
        assertThat(dto.getClasses().get(1).getClassId()).isEqualTo(fighter.getId());
        assertThat(dto.getClasses().get(1).getSubclassId()).isEqualTo(champion.getId());
        assertThat(dto.getSpeciesId()).isEqualTo(hillDwarf.getId());
        assertThat(dto.getSize()).isEqualTo(SizeEnum.MEDIUM);
        assertThat(dto.getAdjustments()).isEmpty();
        assertThat(dto.getUnlinkedClassNames()).isEmpty();
    }

    @Test
    void getForEditListsImportAdjustments() {
        importedCharacter();

        CharacterEditorDTO dto = load(player.getId(), editorId);

        assertThat(dto.getAdjustments()).extracting(ImportAdjustmentRowDTO::getKind, ImportAdjustmentRowDTO::getTarget,
                        ImportAdjustmentRowDTO::getValue)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("VALUE", "ARMOR_CLASS", 11),
                        org.assertj.core.groups.Tuple.tuple("SAVE", "WIS", 3),
                        org.assertj.core.groups.Tuple.tuple("SKILL", "Stealth", -1),
                        org.assertj.core.groups.Tuple.tuple("SPEED", "WALKING", 5),
                        org.assertj.core.groups.Tuple.tuple("SENSE", "DARKVISION", 10));
        assertThat(dto.getAdjustments()).allSatisfy(r -> assertThat(r.getId()).isNotNull());
    }

    @Test
    void unlinkedImportedClassesAreReportedNotDrafted() {
        Character c = created(valid());
        Class unlinked = new Class();
        unlinked.setCharacter(c);
        unlinked.setName("Artificer");
        unlinked.setLevel(2);
        c.getClasses().add(unlinked);
        entityManager.persist(c);
        entityManager.flush();
        entityManager.clear();

        CharacterEditorDTO dto = load(player.getId(), c.getId());

        assertThat(dto.getUnlinkedClassNames()).containsExactly("Artificer");
        assertThat(dto.getClasses()).singleElement().satisfies(e -> assertThat(e.getClassId()).isEqualTo(fighter.getId()));
    }

    @Test
    void otherUserGets403OnAllThree() {
        Character c = created(valid());
        String message = "only the character's owner or the campaign's DM can edit this character";

        for (ResponseEntity<?> response : List.of(
                service.getForEdit(campaign.getId(), outsider.getId(), c.getId()),
                service.update(campaign.getId(), outsider.getId(), c.getId(), valid()),
                service.deleteAdjustment(campaign.getId(), outsider.getId(), c.getId(), "VALUE", 1L))) {
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(response.getBody()).isEqualTo(Map.of("message", message));
        }
    }

    @Test
    void unknownCharacterOrWrongCampaignIs404() {
        Character c = created(valid());
        assertThat(service.getForEdit(campaign.getId(), player.getId(), 999_999L).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.update(campaign.getId(), player.getId(), 999_999L, valid()).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.deleteAdjustment(999_999L, player.getId(), c.getId(), "VALUE", 1L).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void dmCanEdit() {
        Character c = created(valid());
        CharacterDraftDTO draft = valid();
        draft.setName("Renamed By DM");

        assertThat(service.getForEdit(campaign.getId(), dm.getId(), c.getId()).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(service.update(campaign.getId(), dm.getId(), c.getId(), draft).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(characterRepository.findById(c.getId()).orElseThrow().getName()).isEqualTo("Renamed By DM");
    }

    @Test
    void updateReplacesInputs() {
        Species gnome = persistSpecies("Forest Gnome", Set.of(SizeEnum.SMALL), Set.of(Ability.INT, Ability.WIS));
        entityManager.flush();
        Character c = created(valid());
        CharacterDraftDTO draft = valid();
        draft.setName("Balin");
        draft.setSpeciesId(gnome.getId());
        draft.getAbilities().put(Ability.STR, 18);

        ResponseEntity<?> response = service.update(campaign.getId(), player.getId(), c.getId(), draft);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isInstanceOf(CharacterDTO.class);
        entityManager.flush();
        entityManager.clear();
        Character reloaded = characterRepository.findById(c.getId()).orElseThrow();
        assertThat(reloaded.getName()).isEqualTo("Balin");
        assertThat(reloaded.getStrength()).isEqualTo(18);
        assertThat(reloaded.getLinkedSpecies().getId()).isEqualTo(gnome.getId());
        assertThat(reloaded.getSpeciesSpellcastingAbility()).isEqualTo(Ability.WIS);
        assertThat(reloaded.getSize()).isEqualTo(SizeEnum.SMALL);
        assertThat(reloaded.getOwnerId()).isEqualTo(player.getId());
    }

    @Test
    void updateKeepsEntryRowsOfRemainingClasses() {
        CharacterDraftDTO create = valid();
        create.setClasses(new ArrayList<>(List.of(entry(fighter.getId(), 3, champion.getId()),
                entry(wizard.getId(), 2, null))));
        Character c = created(create);
        Class fighterEntry = c.getClasses().stream().filter(e -> e.getLinkedClass().getId().equals(fighter.getId())).findFirst().orElseThrow();
        Class wizardEntry = c.getClasses().stream().filter(e -> e.getLinkedClass().getId().equals(wizard.getId())).findFirst().orElseThrow();
        SpellClass spellClass = new SpellClass();
        spellClass.setCharacterClass(fighterEntry);
        spellClass.setName("Fighter casting");
        fighterEntry.getSpellcasting().add(spellClass);
        Class unlinked = new Class();
        unlinked.setCharacter(c);
        unlinked.setName("Artificer");
        unlinked.setLevel(1);
        unlinked.setFirstClass(false);
        c.getClasses().add(unlinked);
        entityManager.persist(c);
        entityManager.flush();
        Long fighterEntryId = fighterEntry.getId();
        Long wizardEntryId = wizardEntry.getId();
        Long unlinkedId = unlinked.getId();
        Long spellClassId = spellClass.getId();
        CharacterClass cleric = persistClass("Cleric");
        entityManager.flush();
        entityManager.clear();

        CharacterDraftDTO draft = valid();
        draft.setClasses(new ArrayList<>(List.of(entry(cleric.getId(), 1, null),
                entry(fighter.getId(), 5, champion.getId()))));
        assertThat(service.update(campaign.getId(), player.getId(), c.getId(), draft).getStatusCode()).isEqualTo(HttpStatus.OK);
        entityManager.flush();
        entityManager.clear();

        Character reloaded = characterRepository.findById(c.getId()).orElseThrow();
        assertThat(reloaded.getClasses()).hasSize(3);
        Class kept = reloaded.getClasses().stream().filter(e -> e.getId().equals(fighterEntryId)).findFirst().orElseThrow();
        assertThat(kept.getLevel()).isEqualTo(5);
        assertThat(kept.isFirstClass()).isFalse();
        assertThat(kept.getSpellcasting()).extracting(SpellClass::getId).containsExactly(spellClassId);
        assertThat(entityManager.find(SpellClass.class, spellClassId)).isNotNull();
        assertThat(entityManager.find(Class.class, wizardEntryId)).isNull();
        Class survivor = entityManager.find(Class.class, unlinkedId);
        assertThat(survivor).isNotNull();
        assertThat(survivor.isFirstClass()).isFalse();
        Class added = reloaded.getClasses().stream()
                .filter(e -> e.getLinkedClass() != null && cleric.getId().equals(e.getLinkedClass().getId()))
                .findFirst().orElseThrow();
        assertThat(added.getId()).isNotIn(fighterEntryId, wizardEntryId, unlinkedId);
        assertThat(added.isFirstClass()).isTrue();
    }

    @Test
    void updateLeavesImportAdjustmentsUntouched() {
        importedCharacter();
        CharacterDraftDTO draft = valid();
        draft.setClasses(new ArrayList<>(List.of(entry(fighter.getId(), 9, null))));

        assertThat(service.update(campaign.getId(), player.getId(), editorId, draft).getStatusCode()).isEqualTo(HttpStatus.OK);
        entityManager.flush();
        entityManager.clear();

        CharacterEditorDTO dto = load(player.getId(), editorId);
        assertThat(dto.getAdjustments()).extracting(ImportAdjustmentRowDTO::getKind, ImportAdjustmentRowDTO::getValue)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("VALUE", 11),
                        org.assertj.core.groups.Tuple.tuple("SAVE", 3),
                        org.assertj.core.groups.Tuple.tuple("SKILL", -1),
                        org.assertj.core.groups.Tuple.tuple("SPEED", 5),
                        org.assertj.core.groups.Tuple.tuple("SENSE", 10));
    }

    @Test
    void updateDoesNotRetarget() {
        // C8: the service has no ImportAdjustmentService dependency at all, so
        // nothing can re-derive the deltas; the stored values must also be
        // exactly what was there (a level change would move any retargeted one).
        importedCharacter();
        CharacterDraftDTO draft = valid();
        draft.setClasses(new ArrayList<>(List.of(entry(fighter.getId(), 15, null))));

        service.update(campaign.getId(), player.getId(), editorId, draft);
        entityManager.flush();
        entityManager.clear();

        Character reloaded = characterRepository.findById(editorId).orElseThrow();
        assertThat(reloaded.getValueModifications()).extracting(Modification::getValue).containsExactlyInAnyOrder(11, 2);
        assertThat(java.util.Arrays.stream(CharacterEditorService.class.getDeclaredFields())
                .map(f -> f.getType().getSimpleName())).doesNotContain("ImportAdjustmentService");
    }

    @Test
    void updateRejectsAnInvalidDraft() {
        Character c = created(valid());
        CharacterDraftDTO draft = valid();
        draft.setName(" ");
        draft.getAbilities().put(Ability.STR, 18);

        ResponseEntity<?> response = service.update(campaign.getId(), player.getId(), c.getId(), draft);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(((Map<?, ?>) response.getBody()).get("fieldErrors")).isNotNull();
        entityManager.flush();
        entityManager.clear();
        Character reloaded = characterRepository.findById(c.getId()).orElseThrow();
        assertThat(reloaded.getName()).isEqualTo("Thorin");
        assertThat(reloaded.getStrength()).isEqualTo(10);
    }

    @Test
    void updateKeepsUnlinkedImportedEntries() {
        Character c = created(valid());
        Class unlinked = new Class();
        unlinked.setCharacter(c);
        unlinked.setName("Artificer");
        unlinked.setLevel(2);
        unlinked.setFirstClass(true);
        c.getClasses().add(unlinked);
        entityManager.persist(c);
        entityManager.flush();
        Long unlinkedId = unlinked.getId();
        entityManager.clear();

        service.update(campaign.getId(), player.getId(), c.getId(), valid());
        entityManager.flush();
        entityManager.clear();

        Class survivor = entityManager.find(Class.class, unlinkedId);
        assertThat(survivor).isNotNull();
        assertThat(survivor.isFirstClass()).isFalse();
        assertThat(load(player.getId(), c.getId()).getUnlinkedClassNames()).containsExactly("Artificer");
    }

    // ---- Final review fixes ----

    private Class entryOf(Character c, CharacterClass cls) {
        return c.getClasses().stream()
                .filter(e -> e.getLinkedClass() != null && e.getLinkedClass().getId().equals(cls.getId()))
                .findFirst().orElseThrow();
    }

    @Test
    void updateKeepsThePdfClassAndSubclassTextOfAKeptEntry() {
        Character c = created(valid());
        Class imported = entryOf(c, fighter);
        imported.setName("FIGHTER");
        imported.setLinkedSubclass(null);
        imported.setSubclassName("Path of the Storm");
        entityManager.persist(c);
        entityManager.flush();
        Long entryId = imported.getId();
        entityManager.clear();

        CharacterDraftDTO draft = valid();
        draft.getClasses().set(0, entry(fighter.getId(), 3, null));
        assertThat(service.update(campaign.getId(), player.getId(), c.getId(), draft).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        entityManager.flush();
        entityManager.clear();

        Class kept = entityManager.find(Class.class, entryId);
        assertThat(kept.getName()).isEqualTo("FIGHTER");
        assertThat(kept.getSubclassName()).isEqualTo("Path of the Storm");
        assertThat(kept.getLinkedSubclass()).isNull();
    }

    @Test
    void choosingASubclassOnAKeptEntrySetsItsNameAndClearingItKeepsTheText() {
        Character c = created(valid());
        Class imported = entryOf(c, fighter);
        imported.setName("FIGHTER");
        imported.setLinkedSubclass(null);
        imported.setSubclassName("Path of the Storm");
        entityManager.persist(c);
        entityManager.flush();
        Long entryId = imported.getId();
        entityManager.clear();

        service.update(campaign.getId(), player.getId(), c.getId(), valid());   // fighter 3 + Champion
        entityManager.flush();
        entityManager.clear();
        Class linked = entityManager.find(Class.class, entryId);
        assertThat(linked.getSubclassName()).isEqualTo("Champion");
        assertThat(linked.getName()).isEqualTo("FIGHTER");

        CharacterDraftDTO cleared = valid();
        cleared.getClasses().set(0, entry(fighter.getId(), 3, null));
        service.update(campaign.getId(), player.getId(), c.getId(), cleared);
        entityManager.flush();
        entityManager.clear();
        Class after = entityManager.find(Class.class, entryId);
        assertThat(after.getLinkedSubclass()).isNull();
        assertThat(after.getSubclassName()).isEqualTo("Champion");
    }

    private Character withStoredStrength(int strength) {
        Character c = created(valid());
        c.setStrength(strength);
        entityManager.persist(c);
        entityManager.flush();
        entityManager.clear();
        return c;
    }

    @Test
    void updateAcceptsAnUnchangedImportedScoreAbove20() {
        Character c = withStoredStrength(24);
        CharacterDraftDTO draft = valid();
        draft.getAbilities().put(Ability.STR, 24);

        assertThat(service.update(campaign.getId(), player.getId(), c.getId(), draft).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        entityManager.flush();
        entityManager.clear();
        assertThat(characterRepository.findById(c.getId()).orElseThrow().getStrength()).isEqualTo(24);
    }

    @Test
    void updateRejectsChangingAnImportedScoreAbove20() {
        Character c = withStoredStrength(24);
        CharacterDraftDTO draft = valid();
        draft.getAbilities().put(Ability.STR, 25);

        ResponseEntity<?> response = service.update(campaign.getId(), player.getId(), c.getId(), draft);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        @SuppressWarnings("unchecked")
        List<DraftFieldErrorDTO> errors = (List<DraftFieldErrorDTO>) ((Map<?, ?>) response.getBody()).get("fieldErrors");
        assertThat(errors).singleElement().satisfies(e -> {
            assertThat(e.getField()).isEqualTo("abilities.STR");
            assertThat(e.getMessage()).isEqualTo("Enter a score from 1 to 20.");
        });
    }

    @Test
    void updateRejectsAStoredScoreAbove30() {
        Character c = withStoredStrength(31);
        CharacterDraftDTO draft = valid();
        draft.getAbilities().put(Ability.STR, 31);

        assertThat(service.update(campaign.getId(), player.getId(), c.getId(), draft).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createRejectsAScoreAbove20() {
        CharacterDraftDTO draft = valid();
        draft.getAbilities().put(Ability.STR, 24);
        entityManager.flush();

        assertThat(service.create(campaign.getId(), player.getId(), draft).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private Spell persistSpell(String name) {
        return entityManager.persist(new Spell(null, null, name, 0, SpellSchool.EVOCATION, CastingTime.ACTION, 1,
                RangeType.RANGED, 30, AreaOfEffectShape.NONE, null, null, true, false, false,
                null, false, false, 0, DurationUnit.INSTANTANEOUS, "A spell.", ""));
    }

    @Test
    void removingAClassDeletesItsSpellRows() {
        CharacterDraftDTO create = valid();
        create.setClasses(new ArrayList<>(List.of(entry(fighter.getId(), 3, champion.getId()),
                entry(wizard.getId(), 2, null))));
        Character c = created(create);
        Spell bolt = persistSpell("Fire Bolt");
        CharacterSpell wizardSpell = new CharacterSpell(null, c, bolt, true, true);
        wizardSpell.setCharacterClass(entryOf(c, wizard));
        entityManager.persist(wizardSpell);
        CharacterSpell fighterSpell = new CharacterSpell(null, c, bolt, true, true);
        fighterSpell.setCharacterClass(entryOf(c, fighter));
        entityManager.persist(fighterSpell);
        entityManager.flush();
        Long wizardSpellId = wizardSpell.getId();
        Long fighterSpellId = fighterSpell.getId();
        entityManager.clear();

        assertThat(service.update(campaign.getId(), player.getId(), c.getId(), valid()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        entityManager.flush();
        entityManager.clear();

        assertThat(entityManager.find(CharacterSpell.class, wizardSpellId)).isNull();
        assertThat(entityManager.find(CharacterSpell.class, fighterSpellId)).isNotNull();
    }

    @Test
    void aSecondIdenticalSaveAddsNoReviewNote() {
        Species gnome = persistSpecies("Tie Gnome", Set.of(SizeEnum.SMALL), Set.of(Ability.INT, Ability.WIS));
        entityManager.flush();
        CharacterDraftDTO draft = valid();
        draft.setSpeciesId(gnome.getId());
        draft.getAbilities().put(Ability.INT, 14);   // ties WIS 14
        Character c = created(draft);
        String note = c.getManualReviewReason();
        assertThat(note).contains("tie");

        assertThat(service.update(campaign.getId(), player.getId(), c.getId(), draft).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        entityManager.flush();
        entityManager.clear();

        assertThat(characterRepository.findById(c.getId()).orElseThrow().getManualReviewReason()).isEqualTo(note);
    }

    @Test
    void changingAScoreRelinksTheSpecies() {
        Species gnome = persistSpecies("Relink Gnome", Set.of(SizeEnum.SMALL), Set.of(Ability.INT, Ability.WIS));
        entityManager.flush();
        CharacterDraftDTO draft = valid();
        draft.setSpeciesId(gnome.getId());   // WIS 14 beats INT 13
        Character c = created(draft);
        assertThat(c.getSpeciesSpellcastingAbility()).isEqualTo(Ability.WIS);

        draft.getAbilities().put(Ability.INT, 16);
        service.update(campaign.getId(), player.getId(), c.getId(), draft);
        entityManager.flush();
        entityManager.clear();

        assertThat(characterRepository.findById(c.getId()).orElseThrow().getSpeciesSpellcastingAbility())
                .isEqualTo(Ability.INT);
    }

    private ImportAdjustmentRowDTO adjustment(String kind) {
        return load(player.getId(), editorId).getAdjustments().stream()
                .filter(r -> r.getKind().equals(kind)).findFirst().orElseThrow();
    }

    @Test
    void deleteAdjustmentRemovesOnlyThatRowPerKind() {
        importedCharacter();
        for (String kind : List.of("VALUE", "SAVE", "SKILL", "SPEED", "SENSE")) {
            ImportAdjustmentRowDTO target = adjustment(kind);

            ResponseEntity<?> response = service.deleteAdjustment(campaign.getId(), player.getId(), editorId, kind, target.getId());

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            CharacterEditorDTO body = (CharacterEditorDTO) response.getBody();
            assertThat(body.getAdjustments()).extracting(ImportAdjustmentRowDTO::getKind).doesNotContain(kind);
            entityManager.flush();
            entityManager.clear();
        }
        Character reloaded = characterRepository.findById(editorId).orElseThrow();
        // the player's own MANUAL row survives
        assertThat(reloaded.getValueModifications()).extracting(Modification::getLabel).containsExactly("Ring");
        assertThat(load(player.getId(), editorId).getAdjustments()).isEmpty();
    }

    @Test
    void deleteAdjustmentLeavesOtherRowsAndNonAdjustments() {
        importedCharacter();
        Character c = characterRepository.findById(editorId).orElseThrow();
        CharacterValueModification ring = c.getValueModifications().stream()
                .filter(m -> "Ring".equals(m.getLabel())).findFirst().orElseThrow();

        // a manual row is not an adjustment: 404, untouched
        assertThat(service.deleteAdjustment(campaign.getId(), player.getId(), editorId, "VALUE", ring.getId()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        // the id of a VALUE adjustment under another kind: not found there
        ImportAdjustmentRowDTO ac = adjustment("VALUE");
        for (String other : List.of("SAVE", "SKILL", "SPEED", "SENSE")) {
            ImportAdjustmentRowDTO real = adjustment(other);
            if (!real.getId().equals(ac.getId())) {
                assertThat(service.deleteAdjustment(campaign.getId(), player.getId(), editorId, other, ac.getId()).getStatusCode())
                        .isEqualTo(HttpStatus.NOT_FOUND);
            }
        }
        assertThat(load(player.getId(), editorId).getAdjustments()).hasSize(5);
        assertThat(characterRepository.findById(editorId).orElseThrow().getValueModifications()).hasSize(2);
    }

    @Test
    void deleteAdjustmentRejectsUnknownKindAndMissingId() {
        importedCharacter();
        ResponseEntity<?> badKind = service.deleteAdjustment(campaign.getId(), player.getId(), editorId, "BOGUS", 1L);
        assertThat(badKind.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(badKind.getBody()).isEqualTo(Map.of("message", "kind must be one of VALUE, SAVE, SKILL, SPEED, SENSE"));
        assertThat(service.deleteAdjustment(campaign.getId(), player.getId(), editorId, "VALUE", 999_999L).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ---- character creation B1 Task 7: picks ----

    private SkillDefinition athletics;
    private SkillDefinition history;
    private SkillDefinition insight;
    private Feature fightingStyle;
    private Feature archery;
    private Feature defense;
    private Feature fighterSkills;
    private Feature fighterExpertise;
    private Feature toolChoice;

    // Fighter: Fighting Style (Archery / Defense, Defense gives +1 AC), two
    // skills of three, a one-skill Expertise; hill dwarf: one tool.
    private void persistChoices() {
        athletics = persistSkill("Athletics", Ability.STR, Set.of(CharacterSheetView.COMBAT));
        history = persistSkill("History", Ability.INT, Set.of(CharacterSheetView.EXPLORATION));
        insight = persistSkill("Insight", Ability.WIS, Set.of(CharacterSheetView.SOCIAL));
        fightingStyle = choice(fighter, "Fighting Style", SelectionType.OPTIONS, 1);
        archery = option(fightingStyle, "Archery");
        defense = option(fightingStyle, "Defense");
        Passive plusOne = SheetFixtures.passive("Defense",
                SheetFixtures.onValue(AdjustableValue.ARMOR_CLASS, SheetFixtures.flat(ModificationType.BONUS, 1)));
        plusOne.setFeature(defense);
        defense.setPassives(new ArrayList<>(List.of(plusOne)));
        fighterSkills = choice(fighter, "Skills", SelectionType.PROFICIENCY, 2);
        fighterSkills.setProficiencyCategory(ProficiencyCategory.SKILL);
        for (SkillDefinition skill : List.of(athletics, history, insight)) {
            fighterSkills.getAllowedValues().add(FeatureSelectionValue.skill(fighterSkills, skill));
        }
        fighterExpertise = choice(fighter, "Expertise", SelectionType.PROFICIENCY, 1);
        fighterExpertise.setProficiencyCategory(ProficiencyCategory.SKILL);
        fighterExpertise.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        fighterExpertise.setRequiresProficiency(true);
        toolChoice = choice(hillDwarf, "Tool Proficiency", SelectionType.PROFICIENCY, 1);
        toolChoice.setProficiencyCategory(ProficiencyCategory.TOOL);
        toolChoice.getAllowedValues().add(FeatureSelectionValue.value(toolChoice, "SMITHS_TOOLS"));
        toolChoice.getAllowedValues().add(FeatureSelectionValue.value(toolChoice, "MASONS_TOOLS"));
        List.of(fightingStyle, fighterSkills, fighterExpertise, toolChoice).forEach(entityManager::persist);
        entityManager.flush();
    }

    private static Feature choice(FeatureRoot root, String name, SelectionType type, int picks) {
        Feature feature = new Feature();
        feature.setName(name);
        feature.setLevel(1);
        feature.setKind(FeatureKind.CHOICE);
        feature.setSelectionType(type);
        feature.getPickCounts().add(new FeaturePickCount(null, feature, 1, picks));
        root.adopt(feature);
        root.getFeatures().add(feature);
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

    private static PickDraftDTO pick(Feature choice, List<Long> optionIds, List<String> values, List<Long> skillIds) {
        PickDraftDTO pick = new PickDraftDTO();
        pick.setFeatureId(choice.getId());
        pick.setOptionIds(new ArrayList<>(optionIds));
        pick.setValues(new ArrayList<>(values));
        pick.setSkillIds(new ArrayList<>(skillIds));
        return pick;
    }

    private static PickDraftDTO optionPick(Feature choice, Feature... options) {
        return pick(choice, java.util.Arrays.stream(options).map(Feature::getId).toList(), List.of(), List.of());
    }

    private static PickDraftDTO skillPick(Feature choice, SkillDefinition... skills) {
        return pick(choice, List.of(), List.of(), java.util.Arrays.stream(skills).map(SkillDefinition::getId).toList());
    }

    // Fighter level 1, no subclass.
    private CharacterDraftDTO level1(PickDraftDTO... picks) {
        CharacterDraftDTO draft = valid();
        draft.getClasses().set(0, entry(fighter.getId(), 1, null));
        draft.setPicks(new ArrayList<>(List.of(picks)));
        return draft;
    }

    private ResponseEntity<?> update(Long id, CharacterDraftDTO draft) {
        ResponseEntity<?> response = service.update(campaign.getId(), player.getId(), id, draft);
        entityManager.flush();
        entityManager.clear();
        return response;
    }

    private List<CharacterPick> storedPicks(Long id) {
        return characterRepository.findById(id).orElseThrow().getPicks();
    }

    @Test
    void createStoresPicks() {
        persistChoices();

        Character saved = created(level1(
                optionPick(fightingStyle, defense),
                skillPick(fighterSkills, athletics, history),
                pick(toolChoice, List.of(), List.of("SMITHS_TOOLS"), List.of())));

        List<CharacterPick> picks = saved.getPicks();
        assertThat(picks).hasSize(4);
        assertThat(picks.stream().filter(p -> p.getOptionFeature() != null)).singleElement()
                .satisfies(p -> {
                    assertThat(p.getSelectionFeature().getId()).isEqualTo(fightingStyle.getId());
                    assertThat(p.getOptionFeature().getId()).isEqualTo(defense.getId());
                });
        assertThat(picks.stream().filter(p -> p.getSkillDefinition() != null))
                .extracting(p -> p.getSkillDefinition().getId())
                .containsExactly(athletics.getId(), history.getId());
        assertThat(picks.stream().filter(p -> p.getProficiencyValue() != null)).singleElement()
                .satisfies(p -> {
                    assertThat(p.getProficiencyValue()).isEqualTo("SMITHS_TOOLS");
                    assertThat(p.getSelectionFeature().getId()).isEqualTo(toolChoice.getId());
                });
    }

    @Test
    void updateReplacesPicks() {
        persistChoices();
        Character saved = created(level1(optionPick(fightingStyle, archery)));

        assertThat(update(saved.getId(), level1(optionPick(fightingStyle, defense))).getStatusCode())
                .isEqualTo(HttpStatus.OK);

        assertThat(storedPicks(saved.getId())).singleElement()
                .satisfies(p -> assertThat(p.getOptionFeature().getId()).isEqualTo(defense.getId()));
    }

    @Test
    void unchangedPicksKeepTheirRows() {
        persistChoices();
        Character saved = created(level1(optionPick(fightingStyle, defense), skillPick(fighterSkills, athletics)));
        List<Long> ids = storedPicks(saved.getId()).stream().map(CharacterPick::getId).toList();

        assertThat(update(saved.getId(), level1(optionPick(fightingStyle, defense), skillPick(fighterSkills, athletics)))
                .getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(storedPicks(saved.getId())).extracting(CharacterPick::getId).containsExactlyElementsOf(ids);
    }

    @Test
    void nullPicksLeaveStoredPicksAlone() {
        persistChoices();
        Character saved = created(level1(optionPick(fightingStyle, defense)));
        CharacterDraftDTO draft = level1();
        draft.setPicks(null);

        assertThat(update(saved.getId(), draft).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(storedPicks(saved.getId())).singleElement()
                .satisfies(p -> assertThat(p.getOptionFeature().getId()).isEqualTo(defense.getId()));
    }

    @Test
    void emptyPicksClearThem() {
        persistChoices();
        Character saved = created(level1(optionPick(fightingStyle, defense)));

        assertThat(update(saved.getId(), level1()).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(storedPicks(saved.getId())).isEmpty();
    }

    @Test
    void removedClassDropsItsPicks() {
        persistChoices();
        Character saved = created(level1(optionPick(fightingStyle, defense)));
        CharacterDraftDTO draft = level1();
        draft.getClasses().set(0, entry(wizard.getId(), 1, null));

        assertThat(update(saved.getId(), draft).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(storedPicks(saved.getId())).isEmpty();
    }

    @Test
    void invalidPicksAre400() {
        persistChoices();
        Character saved = created(level1(optionPick(fightingStyle, defense)));
        CharacterDraftDTO draft = level1(optionPick(fightingStyle, defense));
        draft.getClasses().set(0, entry(wizard.getId(), 1, null));

        ResponseEntity<?> response = update(saved.getId(), draft);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(storedPicks(saved.getId())).hasSize(1);
    }

    @Test
    void pickedSkillGetsASkillRow() {
        persistChoices();
        Character saved = created(level1());
        Character c = characterRepository.findById(saved.getId()).orElseThrow();
        c.getSkills().removeIf(row -> row.getSkillDefinition().getId().equals(history.getId()));
        entityManager.persist(c);
        entityManager.flush();
        entityManager.clear();

        assertThat(update(saved.getId(), level1(skillPick(fighterSkills, history))).getStatusCode())
                .isEqualTo(HttpStatus.OK);

        CharacterSkill row = characterRepository.findById(saved.getId()).orElseThrow().getSkills().stream()
                .filter(s -> s.getSkillDefinition().getId().equals(history.getId())).findFirst().orElseThrow();
        assertThat(row.getProficiency()).isEqualTo(ProficencyLevel.NONE);
        assertThat(row.getGoverningAbility()).isEqualTo(Ability.INT);
        assertThat(row.isDisadvantage()).isFalse();
    }

    // The assembler can't render such a row, so this goes through applyDraft.
    @Test
    void definitionlessSkillRowDoesNotBreakASkillPick() {
        persistChoices();
        Character c = new Character();
        c.setCampaignId(campaign.getId());
        c.setOwnerId(player.getId());
        CharacterSkill custom = new CharacterSkill();
        custom.setCharacter(c);
        custom.setGoverningAbility(Ability.DEX);
        custom.setProficiency(ProficencyLevel.NONE);
        c.getSkills().add(custom);
        entityManager.persist(c);
        entityManager.flush();

        service.applyDraft(c, level1(skillPick(fighterSkills, athletics)), campaign.getId());

        assertThat(c.getPicks()).hasSize(1);
        assertThat(c.getSkills()).filteredOn(s -> s.getSkillDefinition() != null)
                .extracting(s -> s.getSkillDefinition().getId()).containsExactly(athletics.getId());
    }

    @Test
    void emptyAndKeylessPickEntriesAreIgnored() {
        persistChoices();
        Character saved = created(level1());
        CharacterDraftDTO draft = level1(optionPick(fightingStyle, defense));
        PickDraftDTO keyless = new PickDraftDTO();
        keyless.setOptionIds(new ArrayList<>(List.of(5L)));
        draft.getPicks().add(null);
        draft.getPicks().add(keyless);

        assertThat(update(saved.getId(), draft).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(storedPicks(saved.getId())).singleElement()
                .satisfies(p -> assertThat(p.getOptionFeature().getId()).isEqualTo(defense.getId()));
    }

    // B2b: the prerequisite mirror's total level counts unlinked entries.
    @Test
    void editorDataCarriesUnlinkedClassLevels() {
        Character c = created(valid());
        for (int level : new int[] {3, 2}) {
            Class unlinked = new Class();
            unlinked.setCharacter(c);
            unlinked.setName("Artificer " + level);
            unlinked.setLevel(level);
            c.getClasses().add(unlinked);
        }
        Class withoutLevel = new Class();
        withoutLevel.setCharacter(c);
        withoutLevel.setName("Mystery");
        c.getClasses().add(withoutLevel);
        entityManager.persist(c);
        entityManager.flush();
        entityManager.clear();

        assertThat(load(player.getId(), c.getId()).getUnlinkedClassLevels()).isEqualTo(5);
        assertThat(load(player.getId(), created(valid()).getId()).getUnlinkedClassLevels()).isZero();
    }

    // B2b: the player's own BONUS rows on a score slot; an "Imported
    // adjustment" row, a SET_BASE row and other slots are not counted.
    @Test
    void editorDataCarriesManualScoreBonuses() {
        Character c = created(valid());
        BiConsumer<CharacterValueModification, AdjustableValue> add = (m, slot) -> {
            m.setCharacter(c);
            m.setSlot(slot);
            c.getValueModifications().add(m);
        };
        add.accept(row(new CharacterValueModification(), 2, "Belt", ModificationOrigin.MANUAL), AdjustableValue.STRENGTH);
        add.accept(row(new CharacterValueModification(), 1, "Blessing", ModificationOrigin.MANUAL), AdjustableValue.STRENGTH);
        add.accept(row(new CharacterValueModification(), -1, ImportAdjustmentService.LABEL, ModificationOrigin.MANUAL),
                AdjustableValue.STRENGTH);
        CharacterValueModification setBase = row(new CharacterValueModification(), 19, "Gauntlets", ModificationOrigin.MANUAL);
        setBase.setType(ModificationType.SET_BASE);
        add.accept(setBase, AdjustableValue.CONSTITUTION);
        add.accept(row(new CharacterValueModification(), 1, "Ring", ModificationOrigin.MANUAL), AdjustableValue.ARMOR_CLASS);
        add.accept(row(new CharacterValueModification(), -2, "Curse", ModificationOrigin.MANUAL), AdjustableValue.WISDOM);
        entityManager.persist(c);
        entityManager.flush();
        entityManager.clear();

        assertThat(load(player.getId(), c.getId()).getManualScoreBonuses())
                .containsExactlyInAnyOrderEntriesOf(Map.of(Ability.STR, 3, Ability.WIS, -2));
    }

    @Test
    void editorDataCarriesPicks() {
        persistChoices();
        Character saved = created(level1(
                skillPick(fighterSkills, athletics, history),
                optionPick(fightingStyle, defense),
                pick(toolChoice, List.of(), List.of("MASONS_TOOLS"), List.of())));

        List<PickDraftDTO> picks = load(player.getId(), saved.getId()).getPicks();

        assertThat(picks).extracting(PickDraftDTO::getFeatureId)
                .containsExactly(fighterSkills.getId(), fightingStyle.getId(), toolChoice.getId());
        assertThat(picks.get(0).getSkillIds()).containsExactly(athletics.getId(), history.getId());
        assertThat(picks.get(0).getOptionIds()).isEmpty();
        assertThat(picks.get(1).getOptionIds()).containsExactly(defense.getId());
        assertThat(picks.get(2).getValues()).containsExactly("MASONS_TOOLS");
    }

    @Test
    void editorDataCarriesProficientSkills() {
        persistChoices();
        // A stored FULL skill, a feat-granted one, and one a class grants.
        Character saved = created(level1());
        Character c = characterRepository.findById(saved.getId()).orElseThrow();
        c.getSkills().stream().filter(s -> s.getSkillDefinition().getId().equals(athletics.getId()))
                .forEach(s -> s.setProficiency(ProficencyLevel.FULL));
        Feat feat = new Feat(null, null, "Skilled");
        Passive grant = SheetFixtures.grants("Skilled", skillGrant(history));
        Feature featFeature = SheetFixtures.feature("Skilled", 1);
        grant.setFeature(featFeature);
        featFeature.getPassives().add(grant);
        feat.adopt(featFeature);
        feat.getFeatures().add(featFeature);
        entityManager.persist(feat);
        c.getFeats().add(new CharacterFeat(null, c, "Skilled", feat, 0));
        entityManager.persist(c);
        entityManager.flush();
        entityManager.clear();

        CharacterEditorDTO dto = load(player.getId(), saved.getId());

        assertThat(dto.getProficientSkillIds()).containsExactlyInAnyOrder(athletics.getId(), history.getId());
        assertThat(dto.getProficientSkillIds()).doesNotContain(insight.getId());
    }

    private static ProficiencyEffect skillGrant(SkillDefinition skill) {
        ProficiencyEffect effect = new ProficiencyEffect();
        effect.setCategory(ProficiencyCategory.SKILL);
        effect.setSkillDefinition(skill);
        effect.setLevel(ProficencyLevel.FULL);
        return effect;
    }

    @Test
    void expertiseUsesTheStoredProficiency() {
        persistChoices();
        Character saved = created(level1());
        Character c = characterRepository.findById(saved.getId()).orElseThrow();
        c.getSkills().stream().filter(s -> s.getSkillDefinition().getId().equals(athletics.getId()))
                .forEach(s -> s.setProficiency(ProficencyLevel.FULL));
        entityManager.persist(c);
        entityManager.flush();
        entityManager.clear();

        assertThat(update(saved.getId(), level1(skillPick(fighterExpertise, athletics))).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(update(saved.getId(), level1(skillPick(fighterExpertise, history))).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void importedCharacterKeepsItsAdjustments() {
        persistChoices();
        importedCharacter();
        Character before = characterRepository.findById(editorId).orElseThrow();
        List<Long> adjustmentIds = load(player.getId(), editorId).getAdjustments().stream()
                .map(ImportAdjustmentRowDTO::getId).sorted().toList();
        CharacterDraftDTO draft = level1(optionPick(fightingStyle, defense));
        draft.setName(before.getName());
        int acBefore = ((CharacterDTO) service.update(campaign.getId(), player.getId(), editorId,
                level1()).getBody()).getArmorClass().getValue();

        ResponseEntity<?> response = service.update(campaign.getId(), player.getId(), editorId, draft);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((CharacterDTO) response.getBody()).getArmorClass().getValue()).isEqualTo(acBefore + 1);
        entityManager.flush();
        entityManager.clear();
        assertThat(load(player.getId(), editorId).getAdjustments().stream()
                .map(ImportAdjustmentRowDTO::getId).sorted().toList()).isEqualTo(adjustmentIds);
        assertThat(characterRepository.findById(editorId).orElseThrow().getValueModifications()).hasSize(2);
    }

    // ---- character creation B2a Task 2: ability picks ----

    private Feature asi;
    private Feature scoresOption;
    private Feature featOption;
    private Feature scoresChoice;

    // Fighter level 1 (the level1 helper's level): "Ability Score Increase"
    // nests a two-pick repeatable ability choice, "Feat" nests a feat choice.
    private void persistAsi() {
        persistChoices();
        asi = choice(fighter, "Ability Score Improvement", SelectionType.OPTIONS, 1);
        scoresOption = option(asi, "Ability Score Increase");
        featOption = option(asi, "Feat");
        scoresChoice = new Feature();
        scoresChoice.setName("Scores");
        scoresChoice.setLevel(1);
        scoresChoice.setKind(FeatureKind.CHOICE);
        scoresChoice.setSelectionType(SelectionType.ABILITY);
        scoresChoice.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        scoresChoice.setAllowRepeat(true);
        scoresChoice.getSelectionAbilities().addAll(List.of(Ability.values()));
        scoresChoice.getPickCounts().add(new FeaturePickCount(null, scoresChoice, 1, 2));
        scoresChoice.setParentFeature(scoresOption);
        scoresOption.getOptions().add(scoresChoice);
        entityManager.persist(asi);
        entityManager.flush();
    }

    private static PickDraftDTO abilityPick(Feature choice, String... abilities) {
        PickDraftDTO pick = new PickDraftDTO();
        pick.setFeatureId(choice.getId());
        pick.setAbilities(new ArrayList<>(List.of(abilities)));
        return pick;
    }

    private List<Ability> storedAbilities(Long id) {
        return storedPicks(id).stream().filter(p -> p.getAbility() != null)
                .sorted(java.util.Comparator.comparing(CharacterPick::getId))
                .map(CharacterPick::getAbility).toList();
    }

    @Test
    void abilityPicksAreStoredInOrderWithRepeats() {
        persistAsi();

        Character saved = created(level1(optionPick(asi, scoresOption), abilityPick(scoresChoice, "STR", "STR")));

        assertThat(storedAbilities(saved.getId())).containsExactly(Ability.STR, Ability.STR);
        assertThat(storedPicks(saved.getId())).filteredOn(p -> p.getAbility() != null)
                .allSatisfy(p -> assertThat(p.getSelectionFeature().getId()).isEqualTo(scoresChoice.getId()));
    }

    @Test
    void unchangedAbilityPicksKeepTheirRows() {
        persistAsi();
        Character saved = created(level1(optionPick(asi, scoresOption), abilityPick(scoresChoice, "STR", "CON")));
        List<Long> ids = storedPicks(saved.getId()).stream().map(CharacterPick::getId).sorted().toList();

        assertThat(update(saved.getId(), level1(optionPick(asi, scoresOption), abilityPick(scoresChoice, "STR", "CON")))
                .getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(storedPicks(saved.getId())).extracting(CharacterPick::getId).containsExactlyInAnyOrderElementsOf(ids);
        assertThat(storedAbilities(saved.getId())).containsExactly(Ability.STR, Ability.CON);
    }

    @Test
    void changedAbilityPicksAreReplaced() {
        persistAsi();
        Character saved = created(level1(optionPick(asi, scoresOption), abilityPick(scoresChoice, "STR", "STR")));

        assertThat(update(saved.getId(), level1(optionPick(asi, scoresOption), abilityPick(scoresChoice, "STR", "CON")))
                .getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(storedAbilities(saved.getId())).containsExactly(Ability.STR, Ability.CON);
        assertThat(storedPicks(saved.getId())).filteredOn(p -> p.getOptionFeature() != null).hasSize(1);
    }

    @Test
    void editorDataCarriesAbilityPicks() {
        persistAsi();
        Character saved = created(level1(optionPick(asi, scoresOption), abilityPick(scoresChoice, "DEX", "DEX")));

        List<PickDraftDTO> picks = load(player.getId(), saved.getId()).getPicks();

        PickDraftDTO abilities = picks.stream().filter(p -> p.getFeatureId().equals(scoresChoice.getId()))
                .findFirst().orElseThrow();
        assertThat(abilities.getAbilities()).containsExactly("DEX", "DEX");
        assertThat(abilities.getOptionIds()).isEmpty();
        assertThat(picks.stream().filter(p -> p.getFeatureId().equals(asi.getId())).findFirst().orElseThrow()
                .getAbilities()).isEmpty();
    }

    @Test
    void removingTheScoresOptionIsRejectedWhileItsPicksStay() {
        persistAsi();
        Character saved = created(level1(optionPick(asi, scoresOption), abilityPick(scoresChoice, "STR", "CON")));

        assertThat(update(saved.getId(), level1(optionPick(asi, featOption), abilityPick(scoresChoice, "STR", "CON")))
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(storedAbilities(saved.getId())).containsExactly(Ability.STR, Ability.CON);

        assertThat(update(saved.getId(), level1(optionPick(asi, featOption))).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(storedAbilities(saved.getId())).isEmpty();
        assertThat(storedPicks(saved.getId())).singleElement()
                .satisfies(p -> assertThat(p.getOptionFeature().getId()).isEqualTo(featOption.getId()));
    }

    @Test
    void responseShowsThePick() {
        persistChoices();
        CharacterDTO without = (CharacterDTO) service.create(campaign.getId(), player.getId(), level1()).getBody();

        CharacterDTO with = (CharacterDTO) service.create(campaign.getId(), player.getId(),
                level1(optionPick(fightingStyle, defense), skillPick(fighterSkills, history))).getBody();

        assertThat(with.getArmorClass().getValue()).isEqualTo(without.getArmorClass().getValue() + 1);
        assertThat(with.getSkills().stream().filter(s -> s.getSkillDefinitionId().equals(history.getId())))
                .singleElement().satisfies(s -> assertThat(s.getProficiency()).isEqualTo(ProficencyLevel.FULL));
        assertThat(without.getSkills()).allSatisfy(s -> assertThat(s.getProficiency()).isEqualTo(ProficencyLevel.NONE));
    }

    // ---- character creation B2a Task 5: imported flag, feat increases, score adjustments ----

    @Test
    void editorDataCarriesTheImportedFlag() {
        Character nativeCharacter = created(valid());
        importedCharacter();

        assertThat(load(player.getId(), nativeCharacter.getId()).isImported()).isFalse();
        assertThat(load(player.getId(), editorId).isImported()).isTrue();
    }

    @Test
    void editorDataCarriesFeatIncreases() {
        Character saved = created(valid());
        Character c = characterRepository.findById(saved.getId()).orElseThrow();
        Feat resilient = new Feat(null, null, "Resilient");
        Feature ability = new Feature();
        ability.setName("Ability");
        ability.setLevel(1);
        ability.setKind(FeatureKind.CHOICE);
        ability.setSelectionType(SelectionType.ABILITY);
        ability.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        ability.getSelectionAbilities().addAll(List.of(Ability.values()));
        ability.getPickCounts().add(new FeaturePickCount(null, ability, 1, 1));
        resilient.adopt(ability);
        resilient.getFeatures().add(ability);
        entityManager.persist(resilient);
        CharacterFeat row = new CharacterFeat(null, c, "Resilient (PDF text)", resilient, 0);
        row.getPicks().add(CharacterFeatPick.ability(row, ability, Ability.CON));
        c.getFeats().add(row);
        // An unlinked feat row and a linked one without a "+1" pick add nothing.
        c.getFeats().add(new CharacterFeat(null, c, "Homebrew", null, 1));
        entityManager.persist(c);
        entityManager.flush();
        entityManager.clear();

        CharacterEditorDTO dto = load(player.getId(), saved.getId());

        assertThat(dto.getFeatScoreIncreases())
                .extracting(FeatScoreIncreaseDTO::getFeatName, FeatScoreIncreaseDTO::getAbility,
                        FeatScoreIncreaseDTO::getAmount)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Resilient", Ability.CON, 1));
        assertThat(load(player.getId(), created(valid()).getId()).getFeatScoreIncreases()).isEmpty();
    }

    // The hill dwarf gains CON +2, as species seed v5 gives the seeded one.
    private void persistConIncrease() {
        Feature trait = SheetFixtures.feature("Ability Score Increase", 1, SheetFixtures.passive("Ability Score Increase",
                SheetFixtures.onValue(AdjustableValue.CONSTITUTION, SheetFixtures.flat(ModificationType.BONUS, 2))));
        hillDwarf.adopt(trait);
        hillDwarf.getFeatures().add(trait);
        entityManager.persist(trait);
        entityManager.flush();
    }

    private int derivedScore(Long characterId, Ability ability) {
        entityManager.flush();
        entityManager.clear();
        return calculator.derive(characterRepository.findById(characterId).orElseThrow())
                .abilityScores().get(ability).value();
    }

    @Test
    void scoreAdjustmentsAreListedAndDeletable() {
        persistConIncrease();
        Character c = importedCharacter();   // stored CON 12: the PDF's final score
        CharacterValueModification con = row(new CharacterValueModification(), -2, ImportAdjustmentService.LABEL,
                ModificationOrigin.MANUAL);
        con.setCharacter(c);
        con.setSlot(AdjustableValue.CONSTITUTION);
        c.getValueModifications().add(con);
        entityManager.persist(c);
        assertThat(derivedScore(editorId, Ability.CON)).isEqualTo(12);

        ImportAdjustmentRowDTO listed = load(player.getId(), editorId).getAdjustments().stream()
                .filter(r -> "CONSTITUTION".equals(r.getTarget())).findFirst().orElseThrow();
        assertThat(listed.getKind()).isEqualTo("VALUE");
        assertThat(listed.getValue()).isEqualTo(-2);

        ResponseEntity<?> response = service.deleteAdjustment(campaign.getId(), player.getId(), editorId, "VALUE",
                listed.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((CharacterEditorDTO) response.getBody()).getAdjustments())
                .extracting(ImportAdjustmentRowDTO::getTarget).doesNotContain("CONSTITUTION").contains("ARMOR_CLASS");
        assertThat(derivedScore(editorId, Ability.CON)).isEqualTo(14);
    }

    // Owner ruling: the editor's save never re-targets, also not for a new score pick.
    @Test
    void editorSaveDoesNotRetarget() {
        persistAsi();
        persistConIncrease();
        Character c = importedCharacter();
        CharacterValueModification con = row(new CharacterValueModification(), -2, ImportAdjustmentService.LABEL,
                ModificationOrigin.MANUAL);
        con.setCharacter(c);
        con.setSlot(AdjustableValue.CONSTITUTION);
        c.getValueModifications().add(con);
        entityManager.persist(c);
        assertThat(update(editorId, level1()).getStatusCode()).isEqualTo(HttpStatus.OK);
        List<org.assertj.core.groups.Tuple> adjustments = load(player.getId(), editorId).getAdjustments().stream()
                .map(r -> org.assertj.core.groups.Tuple.tuple(r.getKind(), r.getId(), r.getTarget(), r.getValue()))
                .toList();
        assertThat(adjustments).hasSize(6);
        int strBefore = derivedScore(editorId, Ability.STR);
        int conBefore = derivedScore(editorId, Ability.CON);

        assertThat(update(editorId, level1(optionPick(asi, scoresOption), abilityPick(scoresChoice, "STR", "CON")))
                .getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(load(player.getId(), editorId).getAdjustments().stream()
                .map(r -> org.assertj.core.groups.Tuple.tuple(r.getKind(), r.getId(), r.getTarget(), r.getValue()))
                .toList()).containsExactlyInAnyOrderElementsOf(adjustments);
        assertThat(derivedScore(editorId, Ability.STR)).isEqualTo(strBefore + 1);
        assertThat(derivedScore(editorId, Ability.CON)).isEqualTo(conBefore + 1);
        assertThat(characterRepository.findById(editorId).orElseThrow().isImported()).isTrue();
    }

    // Final-review ruling: the score adjustment sits inside the cap, so a new
    // pick also counts on a high imported score (stored 18, species +2, row -2).
    @Test
    void editorSaveDoesNotRetargetAHighScore() {
        persistAsi();
        persistConIncrease();
        Character c = importedCharacter();
        c.setConstitution(18);
        CharacterValueModification con = row(new CharacterValueModification(), -2, ImportAdjustmentService.LABEL,
                ModificationOrigin.MANUAL);
        con.setCharacter(c);
        con.setSlot(AdjustableValue.CONSTITUTION);
        c.getValueModifications().add(con);
        entityManager.persist(c);
        CharacterDraftDTO before = level1();
        before.getAbilities().put(Ability.CON, 18);
        assertThat(update(editorId, before).getStatusCode()).isEqualTo(HttpStatus.OK);
        List<org.assertj.core.groups.Tuple> adjustments = load(player.getId(), editorId).getAdjustments().stream()
                .map(r -> org.assertj.core.groups.Tuple.tuple(r.getKind(), r.getId(), r.getTarget(), r.getValue()))
                .toList();
        assertThat(adjustments).hasSize(6);
        assertThat(derivedScore(editorId, Ability.CON)).isEqualTo(18);

        CharacterDraftDTO picked = level1(optionPick(asi, scoresOption), abilityPick(scoresChoice, "CON", "CON"));
        picked.getAbilities().put(Ability.CON, 18);
        assertThat(update(editorId, picked).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(load(player.getId(), editorId).getAdjustments().stream()
                .map(r -> org.assertj.core.groups.Tuple.tuple(r.getKind(), r.getId(), r.getTarget(), r.getValue()))
                .toList()).containsExactlyInAnyOrderElementsOf(adjustments);
        assertThat(derivedScore(editorId, Ability.CON)).isEqualTo(20);
    }

    // ---- character creation B2b Task 7: feats ----

    @Autowired
    private PlatformTransactionManager transactionManager;

    private Species featHuman;
    private Feature humanFeat;
    private Feature bonusFeat;
    private Feat alert;
    private Feat lucky;
    private Feat resilient;
    private Feature resilientAbility;
    private Feat versatile;
    private Feature versatileFocus;
    private Feature fireOption;
    private Feature versatileAbility;
    private Feature versatileProficiencies;
    private Feat magicInitiate;
    private Feature magicClass;
    private Feature bardOption;
    private Feature bardSpells;
    private Feature bardCasting;
    private Feature wizardOption;
    private Feature wizardCasting;
    private Feature sorcererOption;
    private Feature sorcererCasting;
    private Feat heavyHitter;
    private Spell mockery;

    // A Variant-Human-like species with one FEAT choice, a second FEAT choice
    // on the fighter, and the feats: two plain ones, Resilient, one with an
    // option / "+1" / skill-or-tool choice each, a Magic-Initiate-shaped one
    // and one needing STR 13.
    private void persistFeats() {
        athletics = persistSkill("Athletics", Ability.STR, Set.of(CharacterSheetView.COMBAT));
        featHuman = persistSpecies("Feat Human", Set.of(SizeEnum.MEDIUM), Set.of());
        humanFeat = choice(featHuman, "Feat", SelectionType.FEAT, 1);
        bonusFeat = choice(fighter, "Bonus Feat", SelectionType.FEAT, 1);
        List.of(humanFeat, bonusFeat).forEach(entityManager::persist);

        alert = new Feat(null, null, "Alert");
        lucky = new Feat(null, null, "Lucky");
        resilient = new Feat(null, null, "Resilient");
        resilientAbility = scoreIncrease(choice(resilient, "Ability", SelectionType.ABILITY, 1), Ability.values());
        resilientAbility.setGrantsSavingThrow(true);

        versatile = new Feat(null, null, "Versatile");
        versatileFocus = choice(versatile, "Focus", SelectionType.OPTIONS, 1);
        fireOption = option(versatileFocus, "Fire");
        option(versatileFocus, "Cold");
        versatileAbility = scoreIncrease(choice(versatile, "Ability", SelectionType.ABILITY, 1), Ability.STR, Ability.DEX);
        versatileProficiencies = choice(versatile, "Proficiencies", SelectionType.PROFICIENCY, 2);
        versatileProficiencies.setProficiencyCategory(ProficiencyCategory.SKILL);
        versatileProficiencies.setSecondProficiencyCategory(ProficiencyCategory.TOOL);

        magicInitiate = new Feat(null, null, "Magic Initiate");
        magicClass = choice(magicInitiate, "Class", SelectionType.OPTIONS, 1);
        bardOption = option(magicClass, "Bard");
        bardSpells = nested(bardOption, "Spell", SelectionType.SPELLS, 1);
        bardSpells.setSpellLevel(0);
        bardCasting = spellcasting(nested(bardOption, "Spellcasting Ability", SelectionType.ABILITY, 1), Ability.CHA);
        wizardOption = option(magicClass, "Wizard");
        nested(wizardOption, "Spell", SelectionType.SPELLS, 1).setSpellLevel(0);
        wizardCasting = spellcasting(nested(wizardOption, "Spellcasting Ability", SelectionType.ABILITY, 1), Ability.INT);
        sorcererOption = option(magicClass, "Sorcerer");
        sorcererCasting = spellcasting(nested(sorcererOption, "Spellcasting Ability", SelectionType.ABILITY, 1),
                Ability.CHA, Ability.WIS);

        heavyHitter = new Feat(null, null, "Heavy Hitter");
        FeatPrerequisite strength = new FeatPrerequisite(null, heavyHitter, 0, FeatPrerequisiteType.MIN_ABILITY);
        strength.setValue(13);
        strength.getAbilities().add(Ability.STR);
        heavyHitter.getPrerequisites().add(strength);

        for (Feat feat : List.of(alert, lucky, resilient, versatile, magicInitiate, heavyHitter)) {
            entityManager.persist(feat);
        }
        mockery = persistSpell("Vicious Mockery");
        entityManager.flush();
    }

    private static Feature nested(Feature option, String name, SelectionType type, int picks) {
        Feature nested = new Feature();
        nested.setName(name);
        nested.setLevel(1);
        nested.setKind(FeatureKind.CHOICE);
        nested.setSelectionType(type);
        nested.getPickCounts().add(new FeaturePickCount(null, nested, 1, picks));
        nested.setParentFeature(option);
        option.getOptions().add(nested);
        return nested;
    }

    private static Feature scoreIncrease(Feature choice, Ability... allowed) {
        choice.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        choice.getSelectionAbilities().addAll(List.of(allowed));
        return choice;
    }

    private static Feature spellcasting(Feature choice, Ability... allowed) {
        choice.setAbilityPurpose(AbilityPurpose.SPELLCASTING);
        choice.getSelectionAbilities().addAll(List.of(allowed));
        return choice;
    }

    private static FeatDraftDTO featEntry(Long rowId, Feat feat, Feature choice, PickDraftDTO... picks) {
        FeatDraftDTO entry = new FeatDraftDTO();
        entry.setId(rowId);
        entry.setFeatId(feat == null ? null : feat.getId());
        entry.setChoiceFeatureId(choice == null ? null : choice.getId());
        entry.setPicks(new ArrayList<>(List.of(picks)));
        return entry;
    }

    // The valid() fighter 3 as a Feat Human, with these feats.
    private CharacterDraftDTO featDraft(FeatDraftDTO... feats) {
        CharacterDraftDTO draft = valid();
        draft.setSpeciesId(featHuman.getId());
        draft.setFeats(new ArrayList<>(List.of(feats)));
        return draft;
    }

    private List<CharacterFeat> storedFeats(Long characterId) {
        return characterRepository.findById(characterId).orElseThrow().getFeats();
    }

    private static CharacterFeat rowOf(List<CharacterFeat> rows, Feat feat) {
        return rows.stream().filter(row -> row.getFeat() != null && row.getFeat().getId().equals(feat.getId()))
                .findFirst().orElseThrow();
    }

    private CharacterFeat storeRow(Long characterId, String name, Feat feat, Feature choice) {
        Character c = characterRepository.findById(characterId).orElseThrow();
        CharacterFeat row = new CharacterFeat(null, c, name, feat, c.getFeats().size());
        row.setChoiceFeature(choice);
        c.getFeats().add(row);
        entityManager.persist(row);
        entityManager.flush();
        return row;
    }

    @SuppressWarnings("unchecked")
    private static List<DraftFieldErrorDTO> fieldErrors(ResponseEntity<?> response) {
        return (List<DraftFieldErrorDTO>) ((Map<?, ?>) response.getBody()).get("fieldErrors");
    }

    // The test's own transaction: what the service's setRollbackOnly marks.
    private boolean transactionIsRollbackOnly() {
        TransactionStatus status = transactionManager.getTransaction(new DefaultTransactionDefinition());
        boolean rollbackOnly = status.isRollbackOnly();
        transactionManager.rollback(status);
        return rollbackOnly;
    }

    @Test
    void createStoresAFeatOnItsChoice() {
        persistFeats();

        Character saved = created(featDraft(featEntry(null, resilient, humanFeat, abilityPick(resilientAbility, "CON"))));

        assertThat(saved.getFeats()).singleElement().satisfies(row -> {
            assertThat(row.getFeatName()).isEqualTo("Resilient");
            assertThat(row.getFeat().getId()).isEqualTo(resilient.getId());
            assertThat(row.getChoiceFeature().getId()).isEqualTo(humanFeat.getId());
            assertThat(row.getPicks()).singleElement().satisfies(pick -> {
                assertThat(pick.getSelectionFeature().getId()).isEqualTo(resilientAbility.getId());
                assertThat(pick.getAbility()).isEqualTo(Ability.CON);
            });
        });
    }

    @Test
    void updateAddsRemovesAndKeepsFeats() {
        persistFeats();
        Character saved = created(featDraft(featEntry(null, alert, humanFeat),
                featEntry(null, resilient, bonusFeat, abilityPick(resilientAbility, "CON"))));
        Long alertId = rowOf(saved.getFeats(), alert).getId();
        CharacterFeat kept = rowOf(saved.getFeats(), resilient);
        Long keptPickId = kept.getPicks().get(0).getId();

        assertThat(update(saved.getId(), featDraft(
                featEntry(kept.getId(), resilient, bonusFeat, abilityPick(resilientAbility, "CON")),
                featEntry(null, lucky, humanFeat))).getStatusCode()).isEqualTo(HttpStatus.OK);

        List<CharacterFeat> rows = storedFeats(saved.getId());
        assertThat(entityManager.find(CharacterFeat.class, alertId)).isNull();
        assertThat(rows).hasSize(2);
        assertThat(rowOf(rows, resilient).getId()).isEqualTo(kept.getId());
        assertThat(rowOf(rows, resilient).getPicks()).extracting(CharacterFeatPick::getId).containsExactly(keptPickId);
        CharacterFeat added = rowOf(rows, lucky);
        assertThat(added.getId()).isNotIn(alertId, kept.getId());
        assertThat(added.getChoiceFeature().getId()).isEqualTo(humanFeat.getId());
        assertThat(added.getPosition()).isGreaterThan(rowOf(rows, resilient).getPosition());
    }

    @Test
    void keptRowKeepsItsUseCounters() {
        persistFeats();
        Character saved = created(featDraft(featEntry(null, alert, humanFeat)));
        CharacterFeat row = saved.getFeats().get(0);
        CharacterUseState counter = entityManager.persist(
                new CharacterUseState(null, saved, resilientAbility, null, row, 1));
        entityManager.flush();
        entityManager.clear();

        assertThat(update(saved.getId(), featDraft(featEntry(row.getId(), alert, humanFeat))).getStatusCode())
                .isEqualTo(HttpStatus.OK);

        CharacterUseState survivor = entityManager.find(CharacterUseState.class, counter.getId());
        assertThat(survivor).isNotNull();
        assertThat(survivor.getCharacterFeat().getId()).isEqualTo(row.getId());
        assertThat(survivor.getUsed()).isEqualTo(1);
    }

    @Test
    void attachAndDetach() {
        persistFeats();
        importedCharacter();
        Long rowId = storeRow(editorId, "Alert", alert, null).getId();
        entityManager.clear();

        assertThat(update(editorId, featDraft(featEntry(rowId, alert, humanFeat))).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(storedFeats(editorId)).singleElement().satisfies(row -> {
            assertThat(row.getId()).isEqualTo(rowId);
            assertThat(row.getChoiceFeature().getId()).isEqualTo(humanFeat.getId());
        });

        assertThat(update(editorId, featDraft(featEntry(rowId, alert, null))).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(storedFeats(editorId)).singleElement().satisfies(row -> {
            assertThat(row.getId()).isEqualTo(rowId);
            assertThat(row.getChoiceFeature()).isNull();
            assertThat(row.getFeatName()).isEqualTo("Alert");
        });
    }

    @Test
    void featPicksAreReplaced() {
        persistFeats();
        Character saved = created(featDraft(featEntry(null, versatile, humanFeat,
                optionPick(versatileFocus, fireOption),
                abilityPick(versatileAbility, "STR"),
                pick(versatileProficiencies, List.of(), List.of("SMITHS_TOOLS"), List.of(athletics.getId())))));
        List<CharacterFeatPick> before = saved.getFeats().get(0).getPicks();
        Long optionPickId = before.stream().filter(p -> p.getOptionFeature() != null).findFirst().orElseThrow().getId();
        Long skillPickId = before.stream().filter(p -> p.getSkillDefinition() != null).findFirst().orElseThrow().getId();

        assertThat(update(saved.getId(), featDraft(featEntry(saved.getFeats().get(0).getId(), versatile, humanFeat,
                optionPick(versatileFocus, fireOption),
                abilityPick(versatileAbility, "DEX"),
                pick(versatileProficiencies, List.of(), List.of("MASONS_TOOLS"), List.of(athletics.getId()))))
        ).getStatusCode()).isEqualTo(HttpStatus.OK);

        List<CharacterFeatPick> after = storedFeats(saved.getId()).get(0).getPicks();
        assertThat(after).hasSize(4);
        assertThat(after).filteredOn(p -> p.getOptionFeature() != null).singleElement()
                .satisfies(p -> assertThat(p.getId()).isEqualTo(optionPickId));
        assertThat(after).filteredOn(p -> p.getSkillDefinition() != null).singleElement()
                .satisfies(p -> assertThat(p.getId()).isEqualTo(skillPickId));
        assertThat(after).filteredOn(p -> p.getAbility() != null).extracting(CharacterFeatPick::getAbility)
                .containsExactly(Ability.DEX);
        assertThat(after).filteredOn(p -> p.getProficiencyValue() != null)
                .extracting(CharacterFeatPick::getProficiencyValue).containsExactly("MASONS_TOOLS");
    }

    // B2b final review: picks null on an entry leaves the row's picks alone; [] clears them.
    @Test
    void entryWithNullPicksKeepsThem() {
        persistFeats();
        Character saved = created(featDraft(featEntry(null, versatile, humanFeat,
                optionPick(versatileFocus, fireOption),
                abilityPick(versatileAbility, "STR"),
                pick(versatileProficiencies, List.of(), List.of("SMITHS_TOOLS"), List.of(athletics.getId())))));
        Long rowId = saved.getFeats().get(0).getId();
        List<Long> ids = saved.getFeats().get(0).getPicks().stream().map(CharacterFeatPick::getId).toList();
        assertThat(ids).hasSize(4);
        FeatDraftDTO untouched = featEntry(rowId, versatile, humanFeat);
        untouched.setPicks(null);

        assertThat(update(saved.getId(), featDraft(untouched)).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(storedFeats(saved.getId()).get(0).getPicks()).extracting(CharacterFeatPick::getId)
                .containsExactlyInAnyOrderElementsOf(ids);

        assertThat(update(saved.getId(), featDraft(featEntry(rowId, versatile, humanFeat))).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(storedFeats(saved.getId()).get(0).getPicks()).isEmpty();
    }

    // Magic Initiate as a Bard, with a spell pick the import stored.
    private Character bardInitiate() {
        persistFeats();
        Character saved = created(featDraft(featEntry(null, magicInitiate, humanFeat, optionPick(magicClass, bardOption))));
        CharacterFeat row = saved.getFeats().get(0);
        row.getPicks().add(CharacterFeatPick.spell(row, bardSpells, mockery));
        entityManager.persist(row);
        entityManager.flush();
        entityManager.clear();
        return saved;
    }

    private static CharacterFeatPick spellPickOf(List<CharacterFeatPick> picks) {
        return picks.stream().filter(p -> p.getSpell() != null).findFirst().orElseThrow();
    }

    // B3a P6: a feat's spell picks follow the draft like its other picks; the
    // automatic one-ability spellcasting pick stays the server's.
    @Test
    void featSpellPicksFollowTheDraft() {
        Character saved = bardInitiate();
        CharacterFeat row = storedFeats(saved.getId()).get(0);
        assertThat(row.getPicks()).hasSize(3);
        Long rowId = row.getId();
        Long spellPickId = spellPickOf(row.getPicks()).getId();
        Long castingPickId = row.getPicks().stream().filter(p -> p.getAbility() != null).findFirst().orElseThrow().getId();
        Spell friends = persistSpell("Friends");
        entityManager.flush();
        entityManager.clear();

        // Unchanged: the row stays.
        assertThat(update(saved.getId(), featDraft(featEntry(rowId, magicInitiate, humanFeat,
                optionPick(magicClass, bardOption), spellPick(bardSpells, mockery)))).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(spellPickOf(storedFeats(saved.getId()).get(0).getPicks()).getId()).isEqualTo(spellPickId);
        entityManager.clear();

        // Another spell: the old pick goes, the new one is added.
        assertThat(update(saved.getId(), featDraft(featEntry(rowId, magicInitiate, humanFeat,
                optionPick(magicClass, bardOption), spellPick(bardSpells, friends)))).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        List<CharacterFeatPick> replaced = storedFeats(saved.getId()).get(0).getPicks();
        assertThat(replaced).filteredOn(p -> p.getSpell() != null).singleElement().satisfies(p -> {
            assertThat(p.getSpell().getId()).isEqualTo(friends.getId());
            assertThat(p.getSelectionFeature().getId()).isEqualTo(bardSpells.getId());
            assertThat(p.getId()).isNotEqualTo(spellPickId);
        });
        entityManager.clear();

        // Not in the draft: removed.
        assertThat(update(saved.getId(), featDraft(featEntry(rowId, magicInitiate, humanFeat,
                optionPick(magicClass, bardOption)))).getStatusCode()).isEqualTo(HttpStatus.OK);
        List<CharacterFeatPick> picks = storedFeats(saved.getId()).get(0).getPicks();
        assertThat(picks).filteredOn(p -> p.getSpell() != null).isEmpty();
        assertThat(picks).filteredOn(p -> p.getAbility() != null).singleElement().satisfies(p -> {
            assertThat(p.getAbility()).isEqualTo(Ability.CHA);
            assertThat(p.getId()).isEqualTo(castingPickId);
        });
    }

    @Test
    void entryWithNullPicksKeepsSpellPicks() {
        Character saved = bardInitiate();
        CharacterFeat row = storedFeats(saved.getId()).get(0);
        List<Long> ids = row.getPicks().stream().map(CharacterFeatPick::getId).toList();
        assertThat(ids).hasSize(3);
        FeatDraftDTO untouched = featEntry(row.getId(), magicInitiate, humanFeat);
        untouched.setPicks(null);
        entityManager.clear();

        assertThat(update(saved.getId(), featDraft(untouched)).getStatusCode()).isEqualTo(HttpStatus.OK);

        List<CharacterFeatPick> picks = storedFeats(saved.getId()).get(0).getPicks();
        assertThat(picks).extracting(CharacterFeatPick::getId).containsExactlyInAnyOrderElementsOf(ids);
        assertThat(picks).filteredOn(p -> p.getSpell() != null).hasSize(1);
    }

    // B3a P6: a spellcasting ability with several allowed abilities is the draft's.
    @Test
    void featSpellcastingAbilityPickFollowsTheDraft() {
        persistFeats();
        Character saved = created(featDraft(featEntry(null, magicInitiate, humanFeat,
                optionPick(magicClass, sorcererOption), abilityPick(sorcererCasting, "WIS"))));
        Long rowId = saved.getFeats().get(0).getId();
        assertThat(saved.getFeats().get(0).getPicks()).filteredOn(p -> p.getAbility() != null).singleElement()
                .satisfies(p -> {
                    assertThat(p.getAbility()).isEqualTo(Ability.WIS);
                    assertThat(p.getSelectionFeature().getId()).isEqualTo(sorcererCasting.getId());
                });
        EditorFeatDTO dto = editorFeat(load(player.getId(), saved.getId()), "Magic Initiate");
        assertThat(picksOf(dto, sorcererCasting).getAbilities()).containsExactly("WIS");
        entityManager.clear();

        assertThat(update(saved.getId(), featDraft(featEntry(rowId, magicInitiate, humanFeat,
                optionPick(magicClass, sorcererOption), abilityPick(sorcererCasting, "CHA")))).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(storedFeats(saved.getId()).get(0).getPicks()).filteredOn(p -> p.getAbility() != null)
                .extracting(CharacterFeatPick::getAbility).containsExactly(Ability.CHA);
        entityManager.clear();

        assertThat(update(saved.getId(), featDraft(featEntry(rowId, magicInitiate, humanFeat,
                optionPick(magicClass, sorcererOption)))).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(storedFeats(saved.getId()).get(0).getPicks()).filteredOn(p -> p.getAbility() != null).isEmpty();
    }

    @Test
    void picksUnderAnUnpickedOptionAreDeleted() {
        Character saved = bardInitiate();
        Long rowId = storedFeats(saved.getId()).get(0).getId();
        entityManager.clear();

        assertThat(update(saved.getId(), featDraft(featEntry(rowId, magicInitiate, humanFeat,
                optionPick(magicClass, wizardOption)))).getStatusCode()).isEqualTo(HttpStatus.OK);

        List<CharacterFeatPick> picks = storedFeats(saved.getId()).get(0).getPicks();
        assertThat(picks).filteredOn(p -> p.getSpell() != null).isEmpty();
        assertThat(picks).filteredOn(p -> p.getOptionFeature() != null).singleElement()
                .satisfies(p -> assertThat(p.getOptionFeature().getId()).isEqualTo(wizardOption.getId()));
        assertThat(picks).filteredOn(p -> p.getAbility() != null).singleElement().satisfies(p -> {
            assertThat(p.getAbility()).isEqualTo(Ability.INT);
            assertThat(p.getSelectionFeature().getId()).isEqualTo(wizardCasting.getId());
        });
    }

    @Test
    void spellcastingAbilityIsFilledAutomatically() {
        persistFeats();
        Character saved = created(featDraft(featEntry(null, magicInitiate, humanFeat, optionPick(magicClass, bardOption))));
        CharacterFeat row = saved.getFeats().get(0);
        assertThat(row.getPicks()).filteredOn(p -> p.getAbility() != null).singleElement().satisfies(p -> {
            assertThat(p.getAbility()).isEqualTo(Ability.CHA);
            assertThat(p.getSelectionFeature().getId()).isEqualTo(bardCasting.getId());
        });

        assertThat(update(saved.getId(), featDraft(featEntry(row.getId(), magicInitiate, humanFeat,
                optionPick(magicClass, sorcererOption)))).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(storedFeats(saved.getId()).get(0).getPicks()).singleElement()
                .satisfies(p -> assertThat(p.getOptionFeature().getId()).isEqualTo(sorcererOption.getId()));
    }

    @Test
    void nullFeatsLeaveStoredFeatsAlone() {
        persistFeats();
        Character saved = created(featDraft(featEntry(null, alert, humanFeat)));
        CharacterDraftDTO draft = featDraft();
        draft.setFeats(null);

        assertThat(update(saved.getId(), draft).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(storedFeats(saved.getId())).singleElement()
                .satisfies(row -> assertThat(row.getFeat().getId()).isEqualTo(alert.getId()));
    }

    @Test
    void emptyFeatsRemoveThem() {
        persistFeats();
        Character saved = created(featDraft(featEntry(null, alert, humanFeat),
                featEntry(null, resilient, bonusFeat, abilityPick(resilientAbility, "CON"))));

        assertThat(update(saved.getId(), featDraft()).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(storedFeats(saved.getId())).isEmpty();
    }

    // The rollback itself is proven on real transactions in
    // NativeCharacterRoundTripTest: here the service joins the test's own
    // transaction, so only the rollback mark can be checked.
    @Test
    void newFeatWithUnmetPrerequisiteIs400AndNothingIsStored() {
        persistFeats();
        long before = characterRepository.count();

        ResponseEntity<?> created = service.create(campaign.getId(), player.getId(),
                featDraft(featEntry(null, heavyHitter, humanFeat)));

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(fieldErrors(created)).singleElement().satisfies(e -> {
            assertThat(e.getTab()).isEqualTo("FEATS");
            assertThat(e.getField()).isEqualTo("feats[0]");
            assertThat(e.getMessage()).isEqualTo("You don't meet this feat's prerequisites.");
        });
        assertThat(characterRepository.count()).isEqualTo(before);
        assertThat(transactionIsRollbackOnly()).isTrue();
    }

    @Test
    void updateWithANewFeatWithUnmetPrerequisiteIs400() {
        persistFeats();
        Character saved = created(featDraft());
        CharacterDraftDTO draft = featDraft(featEntry(null, alert, bonusFeat), featEntry(null, heavyHitter, humanFeat));
        draft.setName("Changed");

        ResponseEntity<?> response = service.update(campaign.getId(), player.getId(), saved.getId(), draft);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(fieldErrors(response)).singleElement().satisfies(e -> {
            assertThat(e.getField()).isEqualTo("feats[1]");
            assertThat(e.getMessage()).isEqualTo("You don't meet this feat's prerequisites.");
        });
        assertThat(transactionIsRollbackOnly()).isTrue();
    }

    @Test
    void existingFeatWithUnmetPrerequisiteIsKept() {
        persistFeats();
        Character saved = created(featDraft());
        Long rowId = storeRow(saved.getId(), "Heavy Hitter", heavyHitter, humanFeat).getId();
        entityManager.clear();

        assertThat(update(saved.getId(), featDraft(featEntry(rowId, heavyHitter, humanFeat))).getStatusCode())
                .isEqualTo(HttpStatus.OK);

        assertThat(storedFeats(saved.getId())).singleElement()
                .satisfies(row -> assertThat(row.getId()).isEqualTo(rowId));
    }

    @Test
    void changingTheFeatOfARowCountsAsNew() {
        persistFeats();
        Character saved = created(featDraft(featEntry(null, alert, humanFeat)));
        Long rowId = saved.getFeats().get(0).getId();

        ResponseEntity<?> response = update(saved.getId(), featDraft(featEntry(rowId, heavyHitter, humanFeat)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(fieldErrors(response)).singleElement().satisfies(e -> {
            assertThat(e.getField()).isEqualTo("feats[0]");
            assertThat(e.getMessage()).isEqualTo("You don't meet this feat's prerequisites.");
        });
    }

    @Test
    void changingTheFeatOfARowReplacesItsPicks() {
        persistFeats();
        Character saved = created(featDraft(featEntry(null, resilient, humanFeat, abilityPick(resilientAbility, "CON"))));
        Long rowId = saved.getFeats().get(0).getId();

        assertThat(update(saved.getId(), featDraft(featEntry(rowId, alert, humanFeat))).getStatusCode())
                .isEqualTo(HttpStatus.OK);

        assertThat(storedFeats(saved.getId())).singleElement().satisfies(row -> {
            assertThat(row.getId()).isEqualTo(rowId);
            assertThat(row.getFeat().getId()).isEqualTo(alert.getId());
            assertThat(row.getFeatName()).isEqualTo("Alert");
            assertThat(row.getPicks()).isEmpty();
        });
    }

    @Test
    void prerequisiteMetThroughTheSameDraft() {
        persistFeats();
        CharacterDraftDTO draft = featDraft(featEntry(null, heavyHitter, humanFeat));
        draft.getAbilities().put(Ability.STR, 13);

        assertThat(created(draft).getFeats()).singleElement()
                .satisfies(row -> assertThat(row.getFeat().getId()).isEqualTo(heavyHitter.getId()));
    }

    private static EditorFeatDTO editorFeat(CharacterEditorDTO dto, String featName) {
        return dto.getFeats().stream().filter(f -> f.getFeatName().equals(featName)).findFirst().orElseThrow();
    }

    private static PickDraftDTO picksOf(EditorFeatDTO feat, Feature selection) {
        return feat.getPicks().stream().filter(p -> p.getFeatureId().equals(selection.getId())).findFirst().orElseThrow();
    }

    @Test
    void editorDataCarriesFeats() {
        Character saved = bardInitiate();
        CharacterDraftDTO draft = featDraft(
                featEntry(storedFeats(saved.getId()).get(0).getId(), magicInitiate, humanFeat,
                        optionPick(magicClass, bardOption), spellPick(bardSpells, mockery)),
                featEntry(null, versatile, bonusFeat, optionPick(versatileFocus, fireOption),
                        abilityPick(versatileAbility, "STR"),
                        pick(versatileProficiencies, List.of(), List.of("SMITHS_TOOLS"), List.of(athletics.getId()))));
        entityManager.clear();
        assertThat(update(saved.getId(), draft).getStatusCode()).isEqualTo(HttpStatus.OK);
        storeRow(saved.getId(), "Homebrew Thing", null, null);
        storeRow(saved.getId(), "Heavy Hitter", heavyHitter, null);
        entityManager.clear();

        CharacterEditorDTO dto = load(player.getId(), saved.getId());

        assertThat(dto.getFeats()).extracting(EditorFeatDTO::getFeatName)
                .containsExactly("Magic Initiate", "Versatile", "Homebrew Thing", "Heavy Hitter");
        EditorFeatDTO initiate = editorFeat(dto, "Magic Initiate");
        assertThat(initiate.getId()).isNotNull();
        assertThat(initiate.getFeatId()).isEqualTo(magicInitiate.getId());
        assertThat(initiate.getChoiceFeatureId()).isEqualTo(humanFeat.getId());
        // B3a P6: the spell pick is listed; the automatic spellcasting-ability pick is not.
        assertThat(initiate.getPicks()).extracting(PickDraftDTO::getFeatureId)
                .containsExactly(magicClass.getId(), bardSpells.getId());
        assertThat(picksOf(initiate, magicClass).getOptionIds()).containsExactly(bardOption.getId());
        assertThat(picksOf(initiate, magicClass).getAbilities()).isEmpty();
        assertThat(picksOf(initiate, bardSpells).getSpellIds()).containsExactly(mockery.getId());
        assertThat(initiate.getUnmetPrerequisites()).isEmpty();
        EditorFeatDTO versatileDto = editorFeat(dto, "Versatile");
        assertThat(versatileDto.getChoiceFeatureId()).isEqualTo(bonusFeat.getId());
        assertThat(picksOf(versatileDto, versatileFocus).getOptionIds()).containsExactly(fireOption.getId());
        assertThat(picksOf(versatileDto, versatileAbility).getAbilities()).containsExactly("STR");
        assertThat(picksOf(versatileDto, versatileProficiencies).getSkillIds()).containsExactly(athletics.getId());
        assertThat(picksOf(versatileDto, versatileProficiencies).getValues()).containsExactly("SMITHS_TOOLS");
        EditorFeatDTO unlinked = editorFeat(dto, "Homebrew Thing");
        assertThat(unlinked.getFeatId()).isNull();
        assertThat(unlinked.getChoiceFeatureId()).isNull();
        assertThat(unlinked.getPicks()).isEmpty();
        assertThat(unlinked.getUnmetPrerequisites()).isEmpty();
        assertThat(editorFeat(dto, "Heavy Hitter").getUnmetPrerequisites()).containsExactly("STR 13+");
    }

    @Test
    void editorDataCarriesStoredProficienciesAndSpellcasting() {
        Character plain = created(valid());
        Character c = created(valid());
        c.getArmorProficiencies().addAll(Set.of(ArmorProficiency.SHIELDS, ArmorProficiency.LIGHT_ARMOR));
        c.getWeaponProficiencies().add(WeaponProficiency.SIMPLE_WEAPONS);
        c.getToolProficiencies().add(ToolProficiency.SMITHS_TOOLS);
        Class entry = entryOf(c, fighter);
        SpellClass spellClass = new SpellClass();
        spellClass.setCharacterClass(entry);
        spellClass.setName("Fighter casting");
        entry.getSpellcasting().add(spellClass);
        entityManager.persist(c);
        entityManager.flush();
        entityManager.clear();

        CharacterEditorDTO dto = load(player.getId(), c.getId());

        assertThat(dto.getStoredProficiencies().getArmor()).containsExactly("LIGHT_ARMOR", "SHIELDS");
        assertThat(dto.getStoredProficiencies().getWeapons()).containsExactly("SIMPLE_WEAPONS");
        assertThat(dto.getStoredProficiencies().getTools()).containsExactly("SMITHS_TOOLS");
        assertThat(dto.isImportedSpellcasting()).isTrue();
        CharacterEditorDTO none = load(player.getId(), plain.getId());
        assertThat(none.getStoredProficiencies().getArmor()).isEmpty();
        assertThat(none.getStoredProficiencies().getWeapons()).isEmpty();
        assertThat(none.getStoredProficiencies().getTools()).isEmpty();
        assertThat(none.isImportedSpellcasting()).isFalse();
    }

    @Test
    void removingAPdfFeatLeavesAdjustmentsAlone() {
        persistFeats();
        importedCharacter();
        CharacterFeat row = storeRow(editorId, "Resilient (PDF)", resilient, null);
        row.getPicks().add(CharacterFeatPick.ability(row, resilientAbility, Ability.CON));
        entityManager.persist(row);
        assertThat(update(editorId, valid()).getStatusCode()).isEqualTo(HttpStatus.OK);
        List<org.assertj.core.groups.Tuple> adjustments = load(player.getId(), editorId).getAdjustments().stream()
                .map(r -> org.assertj.core.groups.Tuple.tuple(r.getKind(), r.getId(), r.getTarget(), r.getValue()))
                .toList();
        int conBefore = derivedScore(editorId, Ability.CON);
        CharacterDraftDTO draft = valid();
        draft.setFeats(new ArrayList<>());

        assertThat(update(editorId, draft).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(storedFeats(editorId)).isEmpty();
        assertThat(load(player.getId(), editorId).getAdjustments().stream()
                .map(r -> org.assertj.core.groups.Tuple.tuple(r.getKind(), r.getId(), r.getTarget(), r.getValue()))
                .toList()).containsExactlyInAnyOrderElementsOf(adjustments);
        assertThat(derivedScore(editorId, Ability.CON)).isEqualTo(conBefore - 1);
    }

    // ---- character creation B3a Task 6: spell picks ----

    private Feature boon;
    private Feature bladeOption;
    private Feature tomeOption;
    private Feature tomeCantrips;
    private Feature fighterCasting;
    private Spell bolt;
    private Spell guidance;
    private Spell light;

    // Fighter: a Pact-Boon-shaped choice whose Tome option nests three
    // cantrips, and a spellcasting ability picked among three.
    private void persistSpellChoices() {
        boon = choice(fighter, "Pact Boon", SelectionType.OPTIONS, 1);
        bladeOption = option(boon, "Blade");
        tomeOption = option(boon, "Tome");
        tomeCantrips = nested(tomeOption, "Cantrips", SelectionType.SPELLS, 3);
        tomeCantrips.setSpellLevel(0);
        fighterCasting = spellcasting(choice(fighter, "Spellcasting Ability", SelectionType.ABILITY, 1),
                Ability.INT, Ability.WIS, Ability.CHA);
        List.of(boon, fighterCasting).forEach(entityManager::persist);
        bolt = persistSpell("Fire Bolt");
        guidance = persistSpell("Guidance");
        light = persistSpell("Light");
        entityManager.flush();
    }

    private static PickDraftDTO spellPick(Feature choice, Spell... spells) {
        PickDraftDTO pick = pick(choice, List.of(), List.of(), List.of());
        pick.setSpellIds(java.util.Arrays.stream(spells).map(Spell::getId).toList());
        return pick;
    }

    private static List<CharacterPick> spellPicks(List<CharacterPick> picks) {
        return picks.stream().filter(p -> p.getSpell() != null).toList();
    }

    @Test
    void spellPicksAreStoredAndReplaced() {
        persistSpellChoices();
        Character saved = created(level1(optionPick(boon, tomeOption), spellPick(tomeCantrips, bolt, guidance)));
        List<CharacterPick> before = spellPicks(saved.getPicks());
        assertThat(before).extracting(p -> p.getSpell().getId()).containsExactly(bolt.getId(), guidance.getId());
        assertThat(before).extracting(p -> p.getSelectionFeature().getId()).containsOnly(tomeCantrips.getId());
        Long boltPickId = before.get(0).getId();
        Long guidancePickId = before.get(1).getId();

        assertThat(update(saved.getId(), level1(optionPick(boon, tomeOption), spellPick(tomeCantrips, bolt, light)))
                .getStatusCode()).isEqualTo(HttpStatus.OK);

        List<CharacterPick> after = spellPicks(storedPicks(saved.getId()));
        assertThat(after).extracting(p -> p.getSpell().getId()).containsExactly(bolt.getId(), light.getId());
        assertThat(after.get(0).getId()).isEqualTo(boltPickId);
        assertThat(entityManager.find(CharacterPick.class, guidancePickId)).isNull();
    }

    @Test
    void changingTheClassOptionDropsItsSpellPicks() {
        persistSpellChoices();
        Character saved = created(level1(optionPick(boon, tomeOption), spellPick(tomeCantrips, bolt, guidance)));

        // The nested choice is closed: its picks can't be kept ...
        assertThat(update(saved.getId(), level1(optionPick(boon, bladeOption), spellPick(tomeCantrips, bolt)))
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(spellPicks(storedPicks(saved.getId()))).hasSize(2);
        entityManager.clear();

        // ... and go with the option.
        assertThat(update(saved.getId(), level1(optionPick(boon, bladeOption))).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(storedPicks(saved.getId())).singleElement()
                .satisfies(p -> assertThat(p.getOptionFeature().getId()).isEqualTo(bladeOption.getId()));
    }

    @Test
    void invalidSpellPickIs400() {
        persistSpellChoices();
        Spell first = persistSpell("Magic Missile");
        first.setLevel(1);
        entityManager.flush();

        ResponseEntity<?> response = service.create(campaign.getId(), player.getId(),
                level1(optionPick(boon, tomeOption), spellPick(tomeCantrips, first)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(fieldErrors(response)).singleElement().satisfies(e -> {
            assertThat(e.getTab()).isEqualTo("CLASS");
            assertThat(e.getField()).isEqualTo("picks[" + tomeCantrips.getId() + "]");
            assertThat(e.getMessage()).isEqualTo("Not an allowed pick.");
        });
    }

    @Test
    void editorDataCarriesSpellPicks() {
        persistFeats();
        persistSpellChoices();
        CharacterDraftDTO draft = featDraft(featEntry(null, magicInitiate, humanFeat,
                optionPick(magicClass, bardOption), spellPick(bardSpells, mockery)));
        draft.setPicks(new ArrayList<>(List.of(optionPick(boon, tomeOption),
                spellPick(tomeCantrips, guidance, bolt), abilityPick(fighterCasting, "WIS"))));
        Character saved = created(draft);

        CharacterEditorDTO dto = load(player.getId(), saved.getId());

        // The class side: spells in pick order, and the picked spellcasting ability.
        assertThat(dto.getPicks()).extracting(PickDraftDTO::getFeatureId)
                .containsExactlyInAnyOrder(boon.getId(), tomeCantrips.getId(), fighterCasting.getId());
        PickDraftDTO cantrips = dto.getPicks().stream()
                .filter(p -> p.getFeatureId().equals(tomeCantrips.getId())).findFirst().orElseThrow();
        assertThat(cantrips.getSpellIds()).containsExactly(guidance.getId(), bolt.getId());
        assertThat(cantrips.getOptionIds()).isEmpty();
        assertThat(dto.getPicks().stream().filter(p -> p.getFeatureId().equals(fighterCasting.getId()))
                .findFirst().orElseThrow().getAbilities()).containsExactly("WIS");
        // The feat side: the spell, not the automatic one-ability pick.
        EditorFeatDTO initiate = editorFeat(dto, "Magic Initiate");
        assertThat(initiate.getPicks()).extracting(PickDraftDTO::getFeatureId)
                .containsExactly(magicClass.getId(), bardSpells.getId());
        assertThat(picksOf(initiate, bardSpells).getSpellIds()).containsExactly(mockery.getId());
        assertThat(storedFeats(saved.getId()).get(0).getPicks()).filteredOn(p -> p.getAbility() != null)
                .singleElement().satisfies(p -> assertThat(p.getAbility()).isEqualTo(Ability.CHA));
    }

    // ---- B3a final fix: a client built before spell picks (no spellPicks flag) ----

    // Such a client never sends spellIds or a picked spellcasting ability.
    private static CharacterDraftDTO olderClient(CharacterDraftDTO draft) {
        draft.setSpellPicks(false);
        return draft;
    }

    private static List<Long> pickIds(List<CharacterPick> picks) {
        return picks.stream().map(CharacterPick::getId).sorted().toList();
    }

    @Test
    void olderClientKeepsClassSideSpellAndCastingPicks() {
        persistSpellChoices();
        Character saved = created(level1(optionPick(boon, tomeOption), spellPick(tomeCantrips, bolt, guidance),
                abilityPick(fighterCasting, "WIS")));
        List<Long> ids = pickIds(saved.getPicks());
        assertThat(ids).hasSize(4);

        assertThat(update(saved.getId(), olderClient(level1(optionPick(boon, tomeOption)))).getStatusCode())
                .isEqualTo(HttpStatus.OK);

        List<CharacterPick> after = storedPicks(saved.getId());
        assertThat(pickIds(after)).isEqualTo(ids);
        assertThat(spellPicks(after)).extracting(p -> p.getSpell().getId())
                .containsExactlyInAnyOrder(bolt.getId(), guidance.getId());
        assertThat(storedAbilities(saved.getId())).containsExactly(Ability.WIS);
    }

    // What it does send for such a choice is applied as before.
    @Test
    void olderClientThatSendsSpellsReplacesThem() {
        persistSpellChoices();
        Character saved = created(level1(optionPick(boon, tomeOption), spellPick(tomeCantrips, bolt, guidance),
                abilityPick(fighterCasting, "WIS")));

        assertThat(update(saved.getId(), olderClient(level1(optionPick(boon, tomeOption),
                spellPick(tomeCantrips, bolt, light), abilityPick(fighterCasting, "CHA")))).getStatusCode())
                .isEqualTo(HttpStatus.OK);

        assertThat(spellPicks(storedPicks(saved.getId()))).extracting(p -> p.getSpell().getId())
                .containsExactlyInAnyOrder(bolt.getId(), light.getId());
        assertThat(storedAbilities(saved.getId())).containsExactly(Ability.CHA);
    }

    @Test
    void olderClientKeepsFeatSideSpellPicks() {
        Character saved = bardInitiate();
        CharacterFeat row = storedFeats(saved.getId()).get(0);
        List<Long> ids = row.getPicks().stream().map(CharacterFeatPick::getId).toList();
        assertThat(ids).hasSize(3);
        Long rowId = row.getId();
        entityManager.clear();

        assertThat(update(saved.getId(), olderClient(featDraft(featEntry(rowId, magicInitiate, humanFeat,
                optionPick(magicClass, bardOption))))).getStatusCode()).isEqualTo(HttpStatus.OK);

        List<CharacterFeatPick> picks = storedFeats(saved.getId()).get(0).getPicks();
        assertThat(picks).extracting(CharacterFeatPick::getId).containsExactlyInAnyOrderElementsOf(ids);
        assertThat(spellPickOf(picks).getSpell().getId()).isEqualTo(mockery.getId());
    }

    @Test
    void olderClientKeepsAFeatsPickedSpellcastingAbility() {
        persistFeats();
        Character saved = created(featDraft(featEntry(null, magicInitiate, humanFeat,
                optionPick(magicClass, sorcererOption), abilityPick(sorcererCasting, "WIS"))));
        Long rowId = saved.getFeats().get(0).getId();
        Long castingPickId = saved.getFeats().get(0).getPicks().stream().filter(p -> p.getAbility() != null)
                .findFirst().orElseThrow().getId();
        entityManager.clear();

        assertThat(update(saved.getId(), olderClient(featDraft(featEntry(rowId, magicInitiate, humanFeat,
                optionPick(magicClass, sorcererOption))))).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(storedFeats(saved.getId()).get(0).getPicks()).filteredOn(p -> p.getAbility() != null)
                .singleElement().satisfies(p -> {
                    assertThat(p.getId()).isEqualTo(castingPickId);
                    assertThat(p.getAbility()).isEqualTo(Ability.WIS);
                    assertThat(p.getSelectionFeature().getId()).isEqualTo(sorcererCasting.getId());
                });
    }

    // Only "the draft did not name it" is suppressed: a closed choice loses its picks.
    @Test
    void olderClientChangingTheClassOptionDropsItsSpellPicks() {
        persistSpellChoices();
        Character saved = created(level1(optionPick(boon, tomeOption), spellPick(tomeCantrips, bolt, guidance)));

        assertThat(update(saved.getId(), olderClient(level1(optionPick(boon, bladeOption)))).getStatusCode())
                .isEqualTo(HttpStatus.OK);

        assertThat(storedPicks(saved.getId())).singleElement()
                .satisfies(p -> assertThat(p.getOptionFeature().getId()).isEqualTo(bladeOption.getId()));
    }

    @Test
    void olderClientLoweringTheLevelDropsTheClosedChoicesPicks() {
        persistSpellChoices();
        Feature laterCantrip = choice(fighter, "Later Cantrip", SelectionType.SPELLS, 1);
        laterCantrip.setLevel(3);
        laterCantrip.setSpellLevel(0);
        Feature laterCasting = spellcasting(choice(fighter, "Later Casting", SelectionType.ABILITY, 1),
                Ability.INT, Ability.WIS);
        laterCasting.setLevel(3);
        List.of(laterCantrip, laterCasting).forEach(entityManager::persist);
        entityManager.flush();
        CharacterDraftDTO level3 = valid();
        level3.setPicks(new ArrayList<>(List.of(spellPick(laterCantrip, bolt), abilityPick(laterCasting, "INT"),
                abilityPick(fighterCasting, "WIS"))));
        Character saved = created(level3);
        assertThat(saved.getPicks()).hasSize(3);

        assertThat(update(saved.getId(), olderClient(level1())).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(storedPicks(saved.getId())).singleElement().satisfies(p -> {
            assertThat(p.getSelectionFeature().getId()).isEqualTo(fighterCasting.getId());
            assertThat(p.getAbility()).isEqualTo(Ability.WIS);
        });
    }

    @Test
    void olderClientUnpickingAFeatOptionDropsItsSpellAndCastingPicks() {
        Character saved = bardInitiate();
        Long rowId = storedFeats(saved.getId()).get(0).getId();
        entityManager.clear();

        assertThat(update(saved.getId(), olderClient(featDraft(featEntry(rowId, magicInitiate, humanFeat,
                optionPick(magicClass, wizardOption))))).getStatusCode()).isEqualTo(HttpStatus.OK);

        List<CharacterFeatPick> picks = storedFeats(saved.getId()).get(0).getPicks();
        assertThat(picks).filteredOn(p -> p.getSpell() != null).isEmpty();
        assertThat(picks).filteredOn(p -> p.getAbility() != null).singleElement()
                .satisfies(p -> assertThat(p.getSelectionFeature().getId()).isEqualTo(wizardCasting.getId()));
    }

    @Test
    void olderClientRemovingAFeatRemovesItsSpellPicks() {
        Character saved = bardInitiate();
        Long spellPickId = spellPickOf(storedFeats(saved.getId()).get(0).getPicks()).getId();
        entityManager.clear();

        assertThat(update(saved.getId(), olderClient(featDraft())).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(storedFeats(saved.getId())).isEmpty();
        assertThat(entityManager.find(CharacterFeatPick.class, spellPickId)).isNull();
    }

    @Test
    void responseShowsTheFeat() {
        persistFeats();
        CharacterDTO without = (CharacterDTO) service.create(campaign.getId(), player.getId(), featDraft()).getBody();

        CharacterDTO with = (CharacterDTO) service.create(campaign.getId(), player.getId(),
                featDraft(featEntry(null, resilient, humanFeat, abilityPick(resilientAbility, "CON")))).getBody();

        assertThat(without.getConstitution().getValue()).isEqualTo(12);
        assertThat(without.isSavingThrowConstitutionProficient()).isFalse();
        assertThat(with.getConstitution().getValue()).isEqualTo(13);
        assertThat(with.isSavingThrowConstitutionProficient()).isTrue();
        assertThat(with.getFeats()).singleElement().satisfies(f -> {
            assertThat(f.getFeatName()).isEqualTo("Resilient");
            assertThat(f.getFeatId()).isEqualTo(resilient.getId());
        });
    }

    // ---- character creation B3b Task 5: chosen spells in the editor data ----

    private Spell persistSpell(String name, int level) {
        Spell spell = new Spell();
        spell.setName(name);
        spell.setLevel(level);
        return entityManager.persist(spell);
    }

    private void storeSpell(Character c, Class through, Spell spell, boolean prepared) {
        CharacterSpell row = new CharacterSpell(null, c, spell, prepared, true);
        row.setCharacterClass(through);
        entityManager.persist(row);
    }

    private Character fighterWizard() {
        CharacterDraftDTO create = valid();
        create.setClasses(new ArrayList<>(List.of(entry(fighter.getId(), 3, champion.getId()),
                entry(wizard.getId(), 2, null))));
        return created(create);
    }

    @Test
    void editorDataCarriesChosenSpellsPerClass() {
        Character c = fighterWizard();
        Class unlinked = new Class();
        unlinked.setCharacter(c);
        unlinked.setName("Artificer");
        unlinked.setLevel(2);
        c.getClasses().add(unlinked);
        entityManager.persist(c);
        // Stored against the order of P8 (level, then name, then id).
        Spell web = persistSpell("Web", 2);
        Spell shield = persistSpell("Shield", 1);
        Spell alarmLowerId = persistSpell("Alarm", 1);
        Spell light = persistSpell("Light", 0);
        Spell alarmHigherId = persistSpell("Alarm", 1);
        Spell switchedOff = persistSpell("Sleep", 1);
        Spell classless = persistSpell("Guidance", 0);
        Spell onUnlinked = persistSpell("Mending", 0);
        Class wizardEntry = entryOf(c, wizard);
        for (Spell spell : List.of(web, shield, alarmHigherId, light, alarmLowerId)) {
            storeSpell(c, wizardEntry, spell, true);
        }
        storeSpell(c, wizardEntry, switchedOff, false);
        storeSpell(c, null, classless, true);
        storeSpell(c, unlinked, onUnlinked, true);
        entityManager.flush();
        entityManager.clear();

        CharacterEditorDTO dto = load(player.getId(), c.getId());

        assertThat(dto.getClasses()).extracting(ClassEntryDraftDTO::getClassId)
                .containsExactly(fighter.getId(), wizard.getId());
        // An entry without chosen spells carries an empty list, never null.
        assertThat(dto.getClasses().get(0).getSpellIds()).isNotNull().isEmpty();
        assertThat(dto.getClasses().get(1).getSpellIds()).containsExactly(light.getId(),
                alarmLowerId.getId(), alarmHigherId.getId(), shield.getId(), web.getId());
    }

    @Test
    void editorDataCarriesSpellcastingAbilities() {
        wizard.setSpellcastingAbility(Ability.INT);
        entityManager.flush();
        Character c = fighterWizard();

        // The class's ability; the fighter has none and is left out.
        assertThat(load(player.getId(), c.getId()).getSpellcastingAbilities())
                .containsExactly(Map.entry(wizard.getId(), Ability.INT));

        // The imported row's ability wins.
        Class wizardEntry = entryOf(c, wizard);
        SpellClass imported = new SpellClass();
        imported.setCharacterClass(wizardEntry);
        imported.setName("Wizard");
        imported.setSpellcastingAbility(Ability.CHA);
        wizardEntry.getSpellcasting().add(imported);
        entityManager.persist(c);
        entityManager.flush();
        entityManager.clear();

        assertThat(load(player.getId(), c.getId()).getSpellcastingAbilities())
                .containsExactly(Map.entry(wizard.getId(), Ability.CHA));
    }

    // The rows the editor does not manage but that block choosing the spell
    // again (check 3), for the client's mirror.
    @Test
    void editorDataCarriesSpellsChosenElsewhere() {
        Character c = fighterWizard();
        Class unlinked = new Class();
        unlinked.setCharacter(c);
        unlinked.setName("Artificer");
        unlinked.setLevel(2);
        c.getClasses().add(unlinked);
        entityManager.persist(c);
        Spell classless = persistSpell("Guidance", 0);
        Spell onUnlinked = persistSpell("Mending", 0);
        Spell switchedOff = persistSpell("Sleep", 1);
        Spell onWizard = persistSpell("Shield", 1);
        storeSpell(c, null, classless, true);
        storeSpell(c, unlinked, onUnlinked, true);
        storeSpell(c, null, switchedOff, false);
        storeSpell(c, entryOf(c, wizard), onWizard, true);
        entityManager.flush();
        entityManager.clear();

        CharacterEditorDTO dto = load(player.getId(), c.getId());

        assertThat(dto.getSpellsChosenElsewhere()).containsOnly(
                Map.entry(classless.getId(), ""), Map.entry(onUnlinked.getId(), "Artificer"));
        assertThat(load(player.getId(), created(valid()).getId()).getSpellsChosenElsewhere()).isEmpty();
    }

    // T13: a draft entry without spellIds is a JSON object without the key.
    @Test
    void absentSpellIdsStayNull() throws Exception {
        com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();

        assertThat(mapper.readValue("{\"classId\":4,\"level\":3}", ClassEntryDraftDTO.class).getSpellIds()).isNull();
        assertThat(new ClassEntryDraftDTO().getSpellIds()).isNull();
        assertThat(mapper.readValue("{\"classId\":4,\"level\":3,\"spellIds\":[]}", ClassEntryDraftDTO.class)
                .getSpellIds()).isEmpty();
    }

    // ---- character creation B3b Task 6: the chosen spells are saved ----

    @Autowired
    private CharacterSpellRepository characterSpellRepository;

    private CharacterClass cleric;

    // Wizard and Cleric as full casters that prepare ability modifier + level
    // (valid(): INT 13 = +1, WIS 14 = +2). Without table rows their cantrip
    // number is unknown, so no limit.
    private void persistCasters() {
        wizard.setSourceKey("wizard");
        wizard.setCasterProgression(CasterProgression.FULL);
        wizard.setSpellcastingAbility(Ability.INT);
        cleric = persistClass("Cleric");
        cleric.setSourceKey("cleric");
        cleric.setCasterProgression(CasterProgression.FULL);
        cleric.setSpellcastingAbility(Ability.WIS);
        entityManager.flush();
    }

    // A spell on the standard list of the given classes.
    private Spell listed(String name, int level, CharacterClass... lists) {
        Spell spell = new Spell();
        spell.setName(name);
        spell.setLevel(level);
        spell.getCastingClasses().addAll(List.of(lists));
        return entityManager.persist(spell);
    }

    private static ClassEntryDraftDTO spellEntry(CharacterClass cls, int level, Spell... spells) {
        ClassEntryDraftDTO e = entry(cls.getId(), level, null);
        e.setSpellIds(new ArrayList<>(java.util.Arrays.stream(spells).map(Spell::getId).toList()));
        return e;
    }

    private CharacterDraftDTO casterDraft(ClassEntryDraftDTO... entries) {
        CharacterDraftDTO draft = valid();
        draft.setClasses(new ArrayList<>(List.of(entries)));
        return draft;
    }

    private CharacterSpell storedRow(Character c, Class through, Spell spell, boolean prepared) {
        CharacterSpell row = new CharacterSpell(null, c, spell, prepared, true);
        row.setCharacterClass(through);
        return entityManager.persist(row);
    }

    // Every spell row of the character as the database has it, in id order.
    private List<CharacterSpell> spellRows(Long characterId) {
        entityManager.flush();
        entityManager.clear();
        return characterSpellRepository.findByCharacterIdWithSpells(characterId);
    }

    private static CharacterSpell spellRow(List<CharacterSpell> rows, Spell spell) {
        return rows.stream().filter(row -> row.getSpell().getId().equals(spell.getId())).findFirst().orElseThrow();
    }

    private static List<Long> rowIds(List<CharacterSpell> rows) {
        return rows.stream().map(CharacterSpell::getId).toList();
    }

    @Test
    void createLinksSpellsToTheirNewEntries() {
        persistCasters();
        Spell guidance = listed("Guidance", 0, cleric);
        Spell bless = listed("Bless", 1, cleric);
        Spell light = listed("Light", 0, wizard);
        Spell shield = listed("Shield", 1, wizard);
        entityManager.flush();

        Character c = created(casterDraft(spellEntry(cleric, 1, guidance, bless), spellEntry(wizard, 1, light, shield)));

        Long clericEntryId = entryOf(c, cleric).getId();
        Long wizardEntryId = entryOf(c, wizard).getId();
        List<CharacterSpell> rows = spellRows(c.getId());
        assertThat(rows).hasSize(4).allSatisfy(row -> {
            assertThat(row.isKnown()).isTrue();
            assertThat(row.isPrepared()).isTrue();
            assertThat(row.getLastModifiedBy()).isEqualTo(player.getId());
            assertThat(row.getLastModifiedAt()).isNotNull();
        });
        assertThat(spellRow(rows, guidance).getCharacterClass().getId()).isEqualTo(clericEntryId);
        assertThat(spellRow(rows, bless).getCharacterClass().getId()).isEqualTo(clericEntryId);
        assertThat(spellRow(rows, light).getCharacterClass().getId()).isEqualTo(wizardEntryId);
        assertThat(spellRow(rows, shield).getCharacterClass().getId()).isEqualTo(wizardEntryId);
    }

    // T13: an older client sends no list.
    @Test
    void absentListLeavesSpellsAlone() {
        persistCasters();
        Spell shield = listed("Shield", 1, wizard);
        Spell web = listed("Web", 2, wizard);
        Spell sleep = listed("Sleep", 1, wizard);
        entityManager.flush();
        Character c = created(casterDraft(spellEntry(wizard, 3, shield, web)));
        storedRow(c, entryOf(c, wizard), sleep, false);
        List<Long> before = rowIds(spellRows(c.getId()));
        assertThat(before).hasSize(3);

        CharacterDraftDTO draft = casterDraft(entry(wizard.getId(), 3, null));
        draft.setName("Changed");
        assertThat(update(c.getId(), draft).getStatusCode()).isEqualTo(HttpStatus.OK);

        List<CharacterSpell> after = spellRows(c.getId());
        assertThat(rowIds(after)).isEqualTo(before);
        assertThat(spellRow(after, shield).isPrepared()).isTrue();
        assertThat(spellRow(after, web).isPrepared()).isTrue();
        assertThat(spellRow(after, sleep).isPrepared()).isFalse();
        assertThat(characterRepository.findById(c.getId()).orElseThrow().getName()).isEqualTo("Changed");
    }

    @Test
    void emptyListRemovesChosenSpells() {
        persistCasters();
        Spell shield = listed("Shield", 1, wizard);
        Spell web = listed("Web", 2, wizard);
        Spell sleep = listed("Sleep", 1, wizard);
        entityManager.flush();
        Character c = created(casterDraft(spellEntry(wizard, 3, shield, web)));
        Long switchedOffId = storedRow(c, entryOf(c, wizard), sleep, false).getId();

        assertThat(update(c.getId(), casterDraft(spellEntry(wizard, 3))).getStatusCode()).isEqualTo(HttpStatus.OK);

        // Only the chosen rows go: the switched-off one is not the editor's (T4).
        assertThat(rowIds(spellRows(c.getId()))).containsExactly(switchedOffId);
    }

    // T9: block new, keep existing. The editor data's lists saved back
    // unchanged never fail and never touch a row, whatever the rows break.
    @Test
    void unchangedSaveKeepsRowIds() {
        persistCasters();
        // Wizard 2 with INT 13: one cantrip, three spells of level 1.
        entityManager.persist(new ClassSpellBudget(null, wizard, 2, 1, null));
        Character c = created(casterDraft(entry(fighter.getId(), 3, champion.getId()), entry(wizard.getId(), 2, null)));
        Class wizardEntry = entryOf(c, wizard);
        Spell everywhere = listed("Shield", 1, wizard);
        List<Spell> throughWizard = List.of(
                listed("Bless", 1, cleric),            // not on the wizard list
                listed("Wish", 9, wizard),             // a level the entry can't cast
                listed("Unlisted", 3),                 // on no list at all
                listed("Sleep", 1, wizard), listed("Alarm", 1, wizard), everywhere,   // six spells of three
                listed("Light", 0, wizard), listed("Mage Hand", 0, wizard));          // two cantrips of one
        throughWizard.forEach(spell -> storedRow(c, wizardEntry, spell, true));
        storedRow(c, null, everywhere, true);                                  // also chosen without a class
        storedRow(c, entryOf(c, fighter), listed("Mending", 0, wizard), true);   // a class that can't choose spells
        List<Long> before = rowIds(spellRows(c.getId()));
        assertThat(before).hasSize(10);

        CharacterDraftDTO draft = valid();
        draft.setClasses(new ArrayList<>(load(player.getId(), c.getId()).getClasses()));
        assertThat(draft.getClasses().get(1).getSpellIds()).hasSize(8);
        entityManager.clear();
        ResponseEntity<?> response = update(c.getId(), draft);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<CharacterSpell> after = spellRows(c.getId());
        assertThat(rowIds(after)).isEqualTo(before);
        assertThat(after).allSatisfy(row -> {
            assertThat(row.isPrepared()).isTrue();
            assertThat(row.getLastModifiedBy()).isNull();   // untouched: nobody is recorded
        });
    }

    @Test
    void removedSpellIsDeleted() {
        persistCasters();
        Spell shield = listed("Shield", 1, wizard);
        Spell web = listed("Web", 2, wizard);
        entityManager.flush();
        Character c = created(casterDraft(spellEntry(wizard, 3, shield, web)));
        Long shieldRowId = spellRow(spellRows(c.getId()), shield).getId();

        assertThat(update(c.getId(), casterDraft(spellEntry(wizard, 3, shield))).getStatusCode())
                .isEqualTo(HttpStatus.OK);

        assertThat(rowIds(spellRows(c.getId()))).containsExactly(shieldRowId);
    }

    // The unique key is (character, spell, class entry): a second row for the
    // same spell of the same entry is impossible, the stored one is used.
    @Test
    void switchedOffRowIsSwitchedOn() {
        persistCasters();
        Spell sleep = listed("Sleep", 1, wizard);
        entityManager.flush();
        Character c = created(casterDraft(spellEntry(wizard, 3)));
        Long rowId = storedRow(c, entryOf(c, wizard), sleep, false).getId();
        entityManager.flush();
        entityManager.clear();

        ResponseEntity<?> response = service.update(campaign.getId(), dm.getId(), c.getId(),
                casterDraft(spellEntry(wizard, 3, sleep)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(spellRows(c.getId())).singleElement().satisfies(row -> {
            assertThat(row.getId()).isEqualTo(rowId);
            assertThat(row.isPrepared()).isTrue();
            assertThat(row.getLastModifiedBy()).isEqualTo(dm.getId());
            assertThat(row.getLastModifiedAt()).isNotNull();
        });
    }

    // T4: a spell without a class, a spell of an unlinked entry and a
    // switched-off row the list does not name are not the editor's.
    @Test
    void rowsOutsideTheEditorAreUntouched() {
        persistCasters();
        Spell shield = listed("Shield", 1, wizard);
        Spell classless = listed("Guidance", 0, cleric);
        Spell onUnlinked = listed("Mending", 0, wizard);
        Spell switchedOff = listed("Sleep", 1, wizard);
        entityManager.flush();
        Character c = created(casterDraft(spellEntry(wizard, 3, shield)));
        Class unlinked = new Class();
        unlinked.setCharacter(c);
        unlinked.setName("Artificer");
        unlinked.setLevel(2);
        c.getClasses().add(unlinked);
        entityManager.persist(c);
        Long classlessId = storedRow(c, null, classless, true).getId();
        Long unlinkedId = storedRow(c, unlinked, onUnlinked, true).getId();
        Long switchedOffId = storedRow(c, entryOf(c, wizard), switchedOff, false).getId();
        entityManager.flush();
        entityManager.clear();

        assertThat(update(c.getId(), casterDraft(spellEntry(wizard, 3))).getStatusCode()).isEqualTo(HttpStatus.OK);

        List<CharacterSpell> rows = spellRows(c.getId());
        assertThat(rowIds(rows)).containsExactly(classlessId, unlinkedId, switchedOffId);
        assertThat(rows).extracting(CharacterSpell::isPrepared).containsExactly(true, true, false);
        assertThat(rows).allSatisfy(row -> assertThat(row.getLastModifiedBy()).isNull());
        assertThat(rows.get(0).getCharacterClass()).isNull();
        assertThat(rows.get(1).getCharacterClass().getName()).isEqualTo("Artificer");
    }

    // T7/T9: the number only blocks adding. The rollback itself is proven on
    // real transactions in NativeCharacterRoundTripTest.tooManySpellsStoresNothing;
    // here the service joins the test's transaction (see the feat tests).
    @Test
    void overTheNumberBlocksOnlyNewSpells() {
        persistCasters();
        Spell[] six = {listed("Alarm", 1, wizard), listed("Shield", 1, wizard), listed("Sleep", 1, wizard),
                listed("Grease", 1, wizard), listed("Web", 2, wizard), listed("Knock", 2, wizard)};
        Spell seventh = listed("Blur", 2, wizard);
        entityManager.flush();
        CharacterDraftDTO draft = casterDraft(spellEntry(wizard, 3, six));
        draft.getAbilities().put(Ability.INT, 16);   // +3 and level 3: six spells
        Character c = created(draft);
        List<Long> before = rowIds(spellRows(c.getId()));
        assertThat(before).hasSize(6);

        // INT lowered: +1 and level 3 is four, the six stay.
        draft.getAbilities().put(Ability.INT, 13);
        assertThat(update(c.getId(), draft).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rowIds(spellRows(c.getId()))).isEqualTo(before);
        // ... and removing one while still over is fine too.
        draft.setClasses(new ArrayList<>(List.of(spellEntry(wizard, 3, java.util.Arrays.copyOf(six, 5)))));
        assertThat(update(c.getId(), draft).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rowIds(spellRows(c.getId()))).isEqualTo(before.subList(0, 5));

        Spell[] more = java.util.Arrays.copyOf(six, 7);
        more[6] = seventh;
        draft.setClasses(new ArrayList<>(List.of(spellEntry(wizard, 3, more))));
        draft.setName("Changed");
        ResponseEntity<?> response = service.update(campaign.getId(), player.getId(), c.getId(), draft);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(fieldErrors(response)).singleElement().satisfies(e -> {
            assertThat(e.getTab()).isEqualTo("SPELLS");
            assertThat(e.getField()).isEqualTo("classes[0].spells");
            assertThat(e.getMessage()).isEqualTo("Too many spells: 7 of 4.");
        });
        // No spell row was written before the check failed.
        assertThat(characterSpellRepository.findByCharacter_Id(c.getId())).hasSize(5);
        assertThat(transactionIsRollbackOnly()).isTrue();
    }

    @Test
    void overTheCantripNumberBlocksOnlyNewCantrips() {
        persistCasters();
        entityManager.persist(new ClassSpellBudget(null, wizard, 3, 3, null));
        Spell[] four = {listed("Light", 0, wizard), listed("Mage Hand", 0, wizard), listed("Fire Bolt", 0, wizard),
                listed("Mending", 0, wizard)};
        entityManager.flush();
        long before = characterRepository.count();

        ResponseEntity<?> response = service.create(campaign.getId(), player.getId(),
                casterDraft(spellEntry(wizard, 3, four)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(fieldErrors(response)).singleElement().satisfies(e -> {
            assertThat(e.getTab()).isEqualTo("SPELLS");
            assertThat(e.getField()).isEqualTo("classes[0].spells");
            assertThat(e.getMessage()).isEqualTo("Too many cantrips: 4 of 3.");
        });
        assertThat(characterRepository.count()).isEqualTo(before);
        assertThat(transactionIsRollbackOnly()).isTrue();
    }

    @Test
    void storedCantripsOverTheNumberStay() {
        persistCasters();
        Spell[] three = {listed("Light", 0, wizard), listed("Mage Hand", 0, wizard), listed("Fire Bolt", 0, wizard)};
        Spell shield = listed("Shield", 1, wizard);
        entityManager.flush();
        Character c = created(casterDraft(spellEntry(wizard, 3, three)));
        List<Long> before = rowIds(spellRows(c.getId()));
        entityManager.persist(new ClassSpellBudget(null, wizard, 3, 2, null));   // now two cantrips
        entityManager.flush();

        // Over through existing cantrips; a new spell of level 1 is another count.
        Spell[] withShield = java.util.Arrays.copyOf(three, 4);
        withShield[3] = shield;
        assertThat(update(c.getId(), casterDraft(spellEntry(wizard, 3, withShield))).getStatusCode())
                .isEqualTo(HttpStatus.OK);

        List<CharacterSpell> after = spellRows(c.getId());
        assertThat(rowIds(after).subList(0, 3)).isEqualTo(before);
        assertThat(after).hasSize(4);
    }

    // Check 6 runs on the character as the draft leaves it: an increase that
    // comes with the same draft counts.
    @Test
    void countUsesTheDerivedScore() {
        persistCasters();
        Spell[] five = {listed("Alarm", 1, wizard), listed("Shield", 1, wizard), listed("Sleep", 1, wizard),
                listed("Grease", 1, wizard), listed("Web", 2, wizard)};
        entityManager.flush();

        // INT 13 (+1) and level 3: four.
        ResponseEntity<?> tooMany = service.create(campaign.getId(), player.getId(),
                casterDraft(spellEntry(wizard, 3, five)));
        assertThat(tooMany.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(fieldErrors(tooMany)).singleElement()
                .satisfies(e -> assertThat(e.getMessage()).isEqualTo("Too many spells: 5 of 4."));

        // The species adds INT +2: 15 (+2) and level 3 is five.
        Feature trait = SheetFixtures.feature("Ability Score Increase", 1, SheetFixtures.passive("Ability Score Increase",
                SheetFixtures.onValue(AdjustableValue.INTELLIGENCE, SheetFixtures.flat(ModificationType.BONUS, 2))));
        hillDwarf.adopt(trait);
        hillDwarf.getFeatures().add(trait);
        entityManager.persist(trait);
        entityManager.flush();

        ResponseEntity<?> fits = service.create(campaign.getId(), player.getId(),
                casterDraft(spellEntry(wizard, 3, five)));
        assertThat(fits.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(spellRows(((CharacterDTO) fits.getBody()).getId())).hasSize(5);
    }

    // The number is the stored entry's: an imported spellcasting row names
    // the ability (SpellcastingAbilities), which a class id alone can't tell.
    @Test
    void countUsesTheEntrysImportedAbility() {
        persistCasters();
        Spell[] six = {listed("Alarm", 1, wizard), listed("Shield", 1, wizard), listed("Sleep", 1, wizard),
                listed("Grease", 1, wizard), listed("Web", 2, wizard), listed("Knock", 2, wizard)};
        entityManager.flush();
        Character c = created(casterDraft(spellEntry(wizard, 3)));
        Class wizardEntry = entryOf(c, wizard);
        SpellClass imported = new SpellClass();
        imported.setCharacterClass(wizardEntry);
        imported.setName("Wizard");
        imported.setSpellcastingAbility(Ability.CHA);   // 15 (+2) and level 3: five, not INT's four
        wizardEntry.getSpellcasting().add(imported);
        entityManager.persist(c);
        entityManager.flush();
        entityManager.clear();

        assertThat(update(c.getId(), casterDraft(spellEntry(wizard, 3, java.util.Arrays.copyOf(six, 5))))
                .getStatusCode()).isEqualTo(HttpStatus.OK);
        ResponseEntity<?> sixth = service.update(campaign.getId(), player.getId(), c.getId(),
                casterDraft(spellEntry(wizard, 3, six)));
        assertThat(sixth.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(fieldErrors(sixth)).singleElement()
                .satisfies(e -> assertThat(e.getMessage()).isEqualTo("Too many spells: 6 of 5."));
    }

    @Test
    void removingAClassRemovesItsSpells() {
        persistCasters();
        Spell bless = listed("Bless", 1, cleric);
        Spell shield = listed("Shield", 1, wizard);
        entityManager.flush();
        Character c = created(casterDraft(spellEntry(cleric, 1, bless), spellEntry(wizard, 1, shield)));
        Long blessRowId = spellRow(spellRows(c.getId()), bless).getId();

        assertThat(update(c.getId(), casterDraft(spellEntry(cleric, 1, bless))).getStatusCode())
                .isEqualTo(HttpStatus.OK);

        assertThat(rowIds(spellRows(c.getId()))).containsExactly(blessRowId);
    }

    // T12/P7: another class in the entry's place is a new entry. The old
    // class's spells are gone and are new to the one that replaces it.
    @Test
    void changingTheClassStartsEmpty() {
        persistCasters();
        Spell bless = listed("Bless", 1, cleric);
        Spell shield = listed("Shield", 1, wizard);
        entityManager.flush();
        Character c = created(casterDraft(spellEntry(wizard, 1, shield)));

        ResponseEntity<?> carried = service.update(campaign.getId(), player.getId(), c.getId(),
                casterDraft(spellEntry(cleric, 1, shield)));
        assertThat(carried.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(fieldErrors(carried)).singleElement().satisfies(e -> {
            assertThat(e.getField()).isEqualTo("classes[0].spells[" + shield.getId() + "]");
            assertThat(e.getMessage()).isEqualTo("Not on the Cleric spell list.");
        });
        entityManager.clear();

        assertThat(update(c.getId(), casterDraft(spellEntry(cleric, 1, bless))).getStatusCode())
                .isEqualTo(HttpStatus.OK);

        Character saved = characterRepository.findById(c.getId()).orElseThrow();
        Long clericEntryId = entryOf(saved, cleric).getId();
        assertThat(spellRows(c.getId())).singleElement().satisfies(row -> {
            assertThat(row.getSpell().getId()).isEqualTo(bless.getId());
            assertThat(row.getCharacterClass().getId()).isEqualTo(clericEntryId);
        });
    }

    // Two stored entries of one class (an import, or a DM link): the save
    // keeps the first and drops the other with its rows. The editor data and
    // the validator treat both entries' spells as that class's, so a listed
    // spell of the dropped entry moves to the kept one instead of vanishing.
    @Test
    void duplicateEntriesOfOneClassKeepTheirSpells() {
        persistCasters();
        Spell shield = listed("Shield", 1, wizard);
        Spell sleep = listed("Sleep", 1, wizard);
        Spell alarm = listed("Alarm", 1, wizard);
        entityManager.flush();
        // Wizard 1 with INT 13: two spells. Three are stored.
        Character c = created(casterDraft(spellEntry(wizard, 1, shield, sleep)));
        Class first = entryOf(c, wizard);
        Class second = new Class();
        second.setCharacter(c);
        second.setName("Wizard");
        second.setLinkedClass(wizard);
        second.setLevel(1);
        c.getClasses().add(second);
        entityManager.persist(c);
        storedRow(c, second, alarm, true);
        List<CharacterSpell> before = spellRows(c.getId());
        Long firstEntryId = first.getId();

        CharacterEditorDTO editor = load(player.getId(), c.getId());
        assertThat(editor.getClasses().get(0).getSpellIds())
                .containsExactlyInAnyOrder(shield.getId(), sleep.getId(), alarm.getId());
        entityManager.clear();
        CharacterDraftDTO draft = casterDraft(spellEntry(wizard, 1, alarm, shield, sleep));
        assertThat(update(c.getId(), draft).getStatusCode()).isEqualTo(HttpStatus.OK);

        Character saved = characterRepository.findById(c.getId()).orElseThrow();
        assertThat(saved.getClasses()).singleElement()
                .satisfies(entry -> assertThat(entry.getId()).isEqualTo(firstEntryId));
        List<CharacterSpell> after = spellRows(c.getId());
        assertThat(after).hasSize(3).allSatisfy(row -> {
            assertThat(row.isPrepared()).isTrue();
            assertThat(row.getCharacterClass().getId()).isEqualTo(firstEntryId);
        });
        assertThat(spellRow(after, shield).getId()).isEqualTo(spellRow(before, shield).getId());
        assertThat(spellRow(after, sleep).getId()).isEqualTo(spellRow(before, sleep).getId());
        assertThat(spellRow(after, alarm).getSpell().getId()).isEqualTo(alarm.getId());
    }

    // ---- background (Part C2) ----------------------------------------------

    @Test
    void editorDataCarriesTheBackground() {
        SkillDefinition insight = persistSkill("Insight", Ability.WIS, Set.of(CharacterSheetView.EXPLORATION));
        SkillDefinition arcana = persistSkill("Arcana", Ability.INT, Set.of(CharacterSheetView.EXPLORATION));
        org.wolvitor.Classes.entities.Background acolyte = new org.wolvitor.Classes.entities.Background();
        acolyte.setName("Acolyte");
        entityManager.persist(acolyte);
        Character c = created(valid());
        c.setLinkedBackground(acolyte);
        CharacterBackgroundReplacement skillRow = new CharacterBackgroundReplacement();
        skillRow.setCharacter(c);
        skillRow.setReplacedSkill(insight);
        skillRow.setReplacementSkill(arcana);
        c.getBackgroundReplacements().add(skillRow);
        CharacterBackgroundReplacement toolRow = new CharacterBackgroundReplacement();
        toolRow.setCharacter(c);
        toolRow.setReplacedTool("SMITHS_TOOLS");
        toolRow.setReplacementTool("MASONS_TOOLS");
        c.getBackgroundReplacements().add(toolRow);
        entityManager.flush();
        entityManager.clear();

        BackgroundDraftDTO background = load(player.getId(), c.getId()).getBackground();

        assertThat(background.getBackgroundId()).isEqualTo(acolyte.getId());
        assertThat(background.getEquipmentItemIds()).isEmpty();
        assertThat(background.getReplacements()).hasSize(2);
        BackgroundReplacementDTO skill = background.getReplacements().get(0);
        assertThat(skill.getReplacedSkillId()).isEqualTo(insight.getId());
        assertThat(skill.getReplacementSkillId()).isEqualTo(arcana.getId());
        assertThat(skill.getReplacedTool()).isNull();
        assertThat(skill.getReplacementTool()).isNull();
        BackgroundReplacementDTO tool = background.getReplacements().get(1);
        assertThat(tool.getReplacedTool()).isEqualTo("SMITHS_TOOLS");
        assertThat(tool.getReplacementTool()).isEqualTo("MASONS_TOOLS");
        assertThat(tool.getReplacedSkillId()).isNull();
        assertThat(tool.getReplacementSkillId()).isNull();
    }

    // ---- saving a background (Part C2 Task 3). H2's schema comes from the
    // entities and has no partial stack index, so what depends on that index
    // (a flagged row beside a bought stack of one item) runs in
    // NativeCharacterRoundTripTest on Postgres. ------------------------------

    @Autowired
    private org.wolvitor.Inventory.repos.InventoryItemRepository inventoryItemRepository;
    @Autowired
    private org.wolvitor.Inventory.services.CharacterInventoryService inventoryService;

    private org.wolvitor.Classes.entities.Background acolyte;
    private org.wolvitor.Classes.entities.Background sage;
    private org.wolvitor.common.entitites.CatalogItem prayerBook;
    private org.wolvitor.common.entitites.CatalogItem prayerWheel;
    private org.wolvitor.common.entitites.CatalogItem holySymbol;
    private org.wolvitor.common.entitites.CatalogItem incense;
    private org.wolvitor.common.entitites.CatalogItem vestments;
    private org.wolvitor.common.entitites.CatalogItem clothes;
    private org.wolvitor.common.entitites.CatalogItem pouch;
    private org.wolvitor.common.entitites.CatalogItem ink;

    private org.wolvitor.common.entitites.CatalogItem persistItem(String name) {
        return entityManager.persist(new org.wolvitor.common.entitites.CatalogItem(null, name, null,
                org.wolvitor.enums.ItemType.GEAR, org.wolvitor.enums.Rarity.COMMON, 1.0));
    }

    private static void equipmentRow(org.wolvitor.Classes.entities.Background background, int quantity,
                                     org.wolvitor.common.entitites.CatalogItem... items) {
        org.wolvitor.Classes.entities.BackgroundEquipment row = new org.wolvitor.Classes.entities.BackgroundEquipment();
        row.setBackground(background);
        row.setPosition(background.getEquipment().size());
        row.setQuantity(quantity);
        row.getItems().addAll(List.of(items));
        background.getEquipment().add(row);
    }

    private static org.wolvitor.Classes.entities.Background newBackground(String name, int gold) {
        org.wolvitor.Classes.entities.Background background = new org.wolvitor.Classes.entities.Background();
        background.setName(name);
        background.setGold(gold);
        return background;
    }

    // Acolyte: a choice of prayer item, then five fixed rows, 15 gold. Sage: two rows, 10 gold.
    private void persistBackgrounds() {
        prayerBook = persistItem("Prayer Book");
        prayerWheel = persistItem("Prayer Wheel");
        holySymbol = persistItem("Holy Symbol");
        incense = persistItem("Incense");
        vestments = persistItem("Vestments");
        clothes = persistItem("Common Clothes");
        pouch = persistItem("Pouch");
        ink = persistItem("Ink");
        acolyte = newBackground("Acolyte", 15);
        equipmentRow(acolyte, 1, prayerBook, prayerWheel);
        equipmentRow(acolyte, 1, holySymbol);
        equipmentRow(acolyte, 5, incense);
        equipmentRow(acolyte, 1, vestments);
        equipmentRow(acolyte, 1, clothes);
        equipmentRow(acolyte, 1, pouch);
        entityManager.persist(acolyte);
        sage = newBackground("Sage", 10);
        equipmentRow(sage, 1, ink);
        equipmentRow(sage, 2, clothes);
        entityManager.persist(sage);
        entityManager.flush();
    }

    private static BackgroundDraftDTO chosen(org.wolvitor.Classes.entities.Background background, Long... itemIds) {
        BackgroundDraftDTO dto = new BackgroundDraftDTO();
        dto.setBackgroundId(background.getId());
        dto.setEquipmentItemIds(new ArrayList<>(java.util.Arrays.asList(itemIds)));
        return dto;
    }

    private BackgroundDraftDTO acolyteDraft() {
        return chosen(acolyte, prayerBook.getId(), holySymbol.getId(), incense.getId(), vestments.getId(),
                clothes.getId(), pouch.getId());
    }

    private BackgroundDraftDTO sageDraft() {
        return chosen(sage, ink.getId(), clothes.getId());
    }

    private static BackgroundDraftDTO noBackground() {
        return new BackgroundDraftDTO();
    }

    private CharacterDraftDTO withBackground(BackgroundDraftDTO background) {
        CharacterDraftDTO draft = valid();
        draft.setBackground(background);
        return draft;
    }

    private void saveOk(Long id, BackgroundDraftDTO background) {
        assertThat(update(id, withBackground(background)).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private List<org.wolvitor.Inventory.entities.InventoryItem> rows(Long characterId) {
        return inventoryItemRepository.findByCharacterIdOrderByIdAsc(characterId);
    }

    private org.wolvitor.Inventory.entities.InventoryItem rowOf(Long characterId, org.wolvitor.common.entitites.CatalogItem item) {
        return rows(characterId).stream().filter(row -> item.getId().equals(row.getCatalogItem().getId()))
                .findFirst().orElseThrow();
    }

    private Character reload(Long id) {
        return characterRepository.findById(id).orElseThrow();
    }

    private void setGold(Long id, Integer gold) {
        reload(id).setGold(gold);
        entityManager.flush();
        entityManager.clear();
    }

    private static Feature grantedPart(FeatureRoot root, String name, String description, SkillDefinition skill) {
        Feature part = new Feature();
        part.setName(name);
        part.setDescription(description);
        part.setLevel(1);
        part.setKind(FeatureKind.GRANTED);
        root.adopt(part);
        root.getFeatures().add(part);
        if (skill != null) {
            Passive passive = new Passive();
            passive.setFeature(part);
            ProficiencyEffect effect = skillGrant(skill);
            effect.setPassive(passive);
            passive.getProficiencyEffects().add(effect);
            part.setPassives(new ArrayList<>(List.of(passive)));
        }
        return part;
    }

    @Test
    void pickingAddsItemsAndGold() {
        persistBackgrounds();
        Character c = created(valid());
        setGold(c.getId(), 20);

        saveOk(c.getId(), acolyteDraft());

        assertThat(rows(c.getId())).hasSize(6)
                .allSatisfy(row -> assertThat(row.isFromBackground()).isTrue());
        assertThat(rowOf(c.getId(), incense).getQuantity()).isEqualTo(5);
        assertThat(rowOf(c.getId(), prayerBook).getQuantity()).isEqualTo(1);
        assertThat(rows(c.getId())).noneMatch(row -> prayerWheel.getId().equals(row.getCatalogItem().getId()));
        assertThat(rows(c.getId())).allSatisfy(row -> {
            assertThat(row.getCampaignId()).isEqualTo(campaign.getId());
            assertThat(row.getUserId()).isEqualTo(player.getId());
        });
        assertThat(reload(c.getId()).getGold()).isEqualTo(35);

        // On create too, from no gold at all.
        Character fresh = created(withBackground(acolyteDraft()));
        assertThat(rows(fresh.getId())).hasSize(6);
        assertThat(fresh.getGold()).isEqualTo(15);
        assertThat(fresh.getLinkedBackground().getId()).isEqualTo(acolyte.getId());
    }

    @Test
    void aChoiceRowLeftOpenGrantsNothing() {
        persistBackgrounds();
        Character c = created(withBackground(chosen(acolyte, null, holySymbol.getId(), incense.getId(),
                vestments.getId(), clothes.getId(), pouch.getId())));

        assertThat(rows(c.getId())).hasSize(5).extracting(row -> row.getCatalogItem().getName())
                .doesNotContain("Prayer Book", "Prayer Wheel");
    }

    @Test
    void aFixedRowIsGrantedEvenWhenItsEntryIsNull() {
        persistBackgrounds();
        Character c = created(withBackground(chosen(acolyte, null, null, null, null, null, null)));

        assertThat(rows(c.getId())).extracting(row -> row.getCatalogItem().getName())
                .containsExactlyInAnyOrder("Holy Symbol", "Incense", "Vestments", "Common Clothes", "Pouch");
        assertThat(rowOf(c.getId(), incense).getQuantity()).isEqualTo(5);
    }

    @Test
    void pickingSetsTheText() {
        persistBackgrounds();
        Character c = created(valid());
        reload(c.getId()).setBackground("Sailor");
        entityManager.flush();
        entityManager.clear();

        saveOk(c.getId(), acolyteDraft());

        assertThat(reload(c.getId()).getBackground()).isEqualTo("Acolyte");
    }

    @Test
    void clearingAfterALinkClearsTheText() {
        persistBackgrounds();
        Character c = created(withBackground(acolyteDraft()));

        saveOk(c.getId(), noBackground());

        Character after = reload(c.getId());
        assertThat(after.getLinkedBackground()).isNull();
        assertThat(after.getBackground()).isNull();
    }

    @Test
    void pdfTextSurvivesASaveWithoutABackground() {
        persistBackgrounds();
        Character c = importedCharacter();
        c.setBackground("Sailor");
        entityManager.flush();
        entityManager.clear();

        saveOk(c.getId(), noBackground());

        assertThat(reload(c.getId()).getBackground()).isEqualTo("Sailor");
        assertThat(reload(c.getId()).getLinkedBackground()).isNull();
    }

    @Test
    void unchangedBackgroundGrantsNothing() {
        persistBackgrounds();
        Character c = created(withBackground(acolyteDraft()));
        List<Long> ids = rows(c.getId()).stream().map(org.wolvitor.Inventory.entities.InventoryItem::getId).toList();

        // The editor's data sends no equipment on a later save.
        saveOk(c.getId(), chosen(acolyte));
        saveOk(c.getId(), chosen(acolyte));
        assertThat(reload(c.getId()).getGold()).isEqualTo(15);
        assertThat(rows(c.getId())).extracting(org.wolvitor.Inventory.entities.InventoryItem::getId).isEqualTo(ids);

        setGold(c.getId(), 0);
        saveOk(c.getId(), chosen(acolyte));
        assertThat(reload(c.getId()).getGold()).isZero();
        assertThat(rows(c.getId())).extracting(org.wolvitor.Inventory.entities.InventoryItem::getId).isEqualTo(ids);
    }

    @Test
    void switchRemovesWhatIsLeftAndKeepsCoins() {
        persistBackgrounds();
        Character c = created(withBackground(acolyteDraft()));
        rowOf(c.getId(), incense).setQuantity(2);
        inventoryItemRepository.delete(rowOf(c.getId(), vestments));
        setGold(c.getId(), 3);

        saveOk(c.getId(), sageDraft());

        assertThat(rows(c.getId())).extracting(row -> row.getCatalogItem().getName())
                .containsExactlyInAnyOrder("Ink", "Common Clothes");
        assertThat(rows(c.getId())).allSatisfy(row -> assertThat(row.isFromBackground()).isTrue());
        assertThat(rowOf(c.getId(), clothes).getQuantity()).isEqualTo(2);
        // 3 kept (nothing refunded or taken back) + Sage's 10.
        assertThat(reload(c.getId()).getGold()).isEqualTo(13);
        assertThat(reload(c.getId()).getBackground()).isEqualTo("Sage");
    }

    @Test
    void clearingRemovesWhatIsLeft() {
        persistBackgrounds();
        Character c = created(withBackground(acolyteDraft()));

        saveOk(c.getId(), noBackground());

        assertThat(rows(c.getId())).isEmpty();
        assertThat(reload(c.getId()).getGold()).isEqualTo(15);
    }

    @Test
    void usedOrMovedItemsAreNotRestored() {
        persistBackgrounds();
        Character c = created(withBackground(acolyteDraft()));
        Long campaignId = campaign.getId();
        // Moved to the party, all of a row and part of one; used up.
        inventoryService.moveToParty(campaignId, player.getId(), c.getId(), rowOf(c.getId(), pouch).getId(),
                new org.wolvitor.dtos.Inventory.InventoryQuantityRequestDTO(1));
        inventoryService.moveToParty(campaignId, player.getId(), c.getId(), rowOf(c.getId(), incense).getId(),
                new org.wolvitor.dtos.Inventory.InventoryQuantityRequestDTO(2));
        inventoryItemRepository.delete(rowOf(c.getId(), vestments));
        entityManager.flush();
        entityManager.clear();

        saveOk(c.getId(), sageDraft());

        assertThat(rows(c.getId())).extracting(row -> row.getCatalogItem().getName())
                .containsExactlyInAnyOrder("Ink", "Common Clothes");
        List<org.wolvitor.Inventory.entities.InventoryItem> party = inventoryItemRepository
                .findByCampaignIdAndUserIdAndCharacterIdIsNullOrderByIdAsc(campaignId,
                        org.wolvitor.Inventory.entities.InventoryItem.PARTY_USER_ID);
        assertThat(party).extracting(row -> row.getCatalogItem().getName(),
                        org.wolvitor.Inventory.entities.InventoryItem::getQuantity,
                        org.wolvitor.Inventory.entities.InventoryItem::isFromBackground)
                .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("Pouch", 1, false),
                        org.assertj.core.groups.Tuple.tuple("Incense", 2, false));
    }

    @Test
    void attunableEquipmentGetsOneRowPerCopy() {
        org.wolvitor.common.entitites.CatalogItem ring = new org.wolvitor.common.entitites.CatalogItem(null,
                "Ring", null, org.wolvitor.enums.ItemType.MAGIC_ITEMS, org.wolvitor.enums.Rarity.RARE, 0.1);
        ring.setAttunable(true);
        entityManager.persist(ring);
        org.wolvitor.Classes.entities.Background noble = newBackground("Noble", 0);
        equipmentRow(noble, 2, ring);
        entityManager.persist(noble);
        entityManager.flush();

        Character c = created(withBackground(chosen(noble, ring.getId())));

        assertThat(rows(c.getId())).hasSize(2).allSatisfy(row -> {
            assertThat(row.getQuantity()).isEqualTo(1);
            assertThat(row.isStackable()).isFalse();
            assertThat(row.isFromBackground()).isTrue();
        });
        // A background without gold adds none: a character with no coins stays so.
        assertThat(c.getGold()).isNull();
    }

    @Test
    void importedGetsNoItemsNoGold() {
        persistBackgrounds();
        Character c = importedCharacter();
        SkillDefinition stealth = c.getSkills().iterator().next().getSkillDefinition();
        entityManager.clear();
        org.wolvitor.Classes.entities.Background stored = entityManager.find(
                org.wolvitor.Classes.entities.Background.class, acolyte.getId());
        grantedPart(stored, "Shelter", null, stealth);
        entityManager.flush();
        setGold(c.getId(), 7);

        ResponseEntity<?> response = update(c.getId(), withBackground(chosen(acolyte)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        CharacterDTO dto = (CharacterDTO) response.getBody();
        assertThat(dto.getSkills()).filteredOn(skill -> skill.getSkillDefinitionId().equals(stealth.getId()))
                .singleElement().satisfies(skill -> assertThat(skill.getProficiency()).isEqualTo(ProficencyLevel.FULL));
        assertThat(dto.getBackgroundFeatures()).extracting(org.wolvitor.dtos.CharacterSheet.BackgroundFeatureDTO::getName)
                .containsExactly("Shelter");
        assertThat(rows(c.getId())).isEmpty();
        assertThat(reload(c.getId()).getGold()).isEqualTo(7);
        assertThat(reload(c.getId()).getBackground()).isEqualTo("Acolyte");
    }

    @Test
    void importedSwitchTouchesNothingInTheInventory() {
        persistBackgrounds();
        Character c = importedCharacter();
        saveOk(c.getId(), chosen(acolyte));
        inventoryItemRepository.save(org.wolvitor.Inventory.entities.InventoryItem.forCharacter(
                campaign.getId(), player.getId(), c.getId(), pouch, 2));
        setGold(c.getId(), 7);

        saveOk(c.getId(), chosen(sage));
        assertThat(rows(c.getId())).singleElement().satisfies(row -> assertThat(row.getQuantity()).isEqualTo(2));
        assertThat(reload(c.getId()).getGold()).isEqualTo(7);

        saveOk(c.getId(), noBackground());
        assertThat(rows(c.getId())).hasSize(1);
        assertThat(reload(c.getId()).getGold()).isEqualTo(7);
        // No gold is ever received, so nothing is recorded.
        assertThat(reload(c.getId()).getGoldBackgroundIds()).isEmpty();
        assertThat(load(player.getId(), c.getId()).getBackgroundsWithGold()).isEmpty();
    }

    // Owner ruling: a background's gold comes only the first time the
    // character takes it; its items come with every switch to it.
    @Test
    void switchingBackAddsTheItemsButNoGold() {
        persistBackgrounds();
        Character c = created(valid());

        saveOk(c.getId(), acolyteDraft());
        assertThat(reload(c.getId()).getGold()).isEqualTo(15);
        saveOk(c.getId(), sageDraft());
        assertThat(reload(c.getId()).getGold()).isEqualTo(25);
        saveOk(c.getId(), acolyteDraft());

        assertThat(reload(c.getId()).getGold()).isEqualTo(25);
        assertThat(rows(c.getId())).hasSize(6).allSatisfy(row -> assertThat(row.isFromBackground()).isTrue())
                .extracting(row -> row.getCatalogItem().getName()).doesNotContain("Ink");
        assertThat(reload(c.getId()).getGoldBackgroundIds()).containsExactlyInAnyOrder(acolyte.getId(), sage.getId());

        // And to Sage again: its items, no gold.
        saveOk(c.getId(), sageDraft());
        assertThat(reload(c.getId()).getGold()).isEqualTo(25);
        assertThat(rows(c.getId())).extracting(row -> row.getCatalogItem().getName())
                .containsExactlyInAnyOrder("Ink", "Common Clothes");
    }

    @Test
    void clearingAndRePickingAddsNoGold() {
        persistBackgrounds();
        Character c = created(withBackground(acolyteDraft()));

        saveOk(c.getId(), noBackground());
        saveOk(c.getId(), acolyteDraft());

        assertThat(reload(c.getId()).getGold()).isEqualTo(15);
        assertThat(rows(c.getId())).hasSize(6);
    }

    @Test
    void aNewCharactersFirstBackgroundRecordsItsGold() {
        persistBackgrounds();
        Character c = created(withBackground(acolyteDraft()));

        assertThat(reload(c.getId()).getGold()).isEqualTo(15);
        assertThat(reload(c.getId()).getGoldBackgroundIds()).containsExactly(acolyte.getId());
        assertThat(load(player.getId(), c.getId()).getBackgroundsWithGold()).containsExactly(acolyte.getId());

        // A character without a background has received none.
        Character plain = created(valid());
        assertThat(load(player.getId(), plain.getId()).getBackgroundsWithGold()).isEmpty();
    }

    // Acolyte: a fixed Insight the species also grants (a duplicate), and a
    // choice of order. Returns the option picked.
    private Feature backgroundWithDuplicateAndChoice(SkillDefinition insight) {
        grantedPart(hillDwarf, "Dwarf Insight", null, insight);
        grantedPart(acolyte, "Temple Insight", "You read people.", insight);
        Feature order = choice(acolyte, "Order", SelectionType.OPTIONS, 1);
        Feature sun = option(order, "Order of the Sun");
        sun.setDescription("Sunlit.");
        option(order, "Order of the Moon");
        entityManager.flush();
        return sun;
    }

    private static BackgroundReplacementDTO skillReplacement(SkillDefinition replaced, SkillDefinition replacement) {
        BackgroundReplacementDTO row = new BackgroundReplacementDTO();
        row.setReplacedSkillId(replaced.getId());
        row.setReplacementSkillId(replacement.getId());
        return row;
    }

    private Character acolyteWithPickAndReplacement(SkillDefinition insight, SkillDefinition arcana, Feature sun) {
        BackgroundDraftDTO background = acolyteDraft();
        background.setReplacements(new ArrayList<>(List.of(skillReplacement(insight, arcana))));
        CharacterDraftDTO draft = withBackground(background);
        draft.setPicks(new ArrayList<>(List.of(optionPick(sun.getParentFeature(), sun))));
        Character c = created(draft);
        assertThat(c.getPicks()).hasSize(1);
        assertThat(c.getBackgroundReplacements()).hasSize(1);
        return c;
    }

    @Test
    void aReplacementSkillGetsARowAndCountsOnTheSheet() {
        persistBackgrounds();
        SkillDefinition insight = persistSkill("Insight", Ability.WIS, Set.of(CharacterSheetView.EXPLORATION));
        SkillDefinition arcana = persistSkill("Arcana", Ability.INT, Set.of(CharacterSheetView.EXPLORATION));
        Feature sun = backgroundWithDuplicateAndChoice(insight);
        CharacterDraftDTO draft = withBackground(acolyteDraft());
        draft.getBackground().setReplacements(new ArrayList<>(List.of(skillReplacement(insight, arcana))));
        draft.setPicks(new ArrayList<>(List.of(optionPick(sun.getParentFeature(), sun))));

        ResponseEntity<?> response = service.create(campaign.getId(), player.getId(), draft);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        CharacterDTO dto = (CharacterDTO) response.getBody();
        assertThat(dto.getSkills()).filteredOn(skill -> skill.getSkillDefinitionId().equals(arcana.getId()))
                .singleElement().satisfies(skill -> assertThat(skill.getProficiency()).isEqualTo(ProficencyLevel.FULL));
        entityManager.flush();
        entityManager.clear();
        // The stored level stays NONE: the baseline must not outlive the replacement
        // (the validator and the client add the current replacements themselves).
        assertThat(load(player.getId(), dto.getId()).getProficientSkillIds()).doesNotContain(arcana.getId());
    }

    @Test
    void unchangedReplacementsKeepTheirRows() {
        persistBackgrounds();
        SkillDefinition insight = persistSkill("Insight", Ability.WIS, Set.of(CharacterSheetView.EXPLORATION));
        SkillDefinition arcana = persistSkill("Arcana", Ability.INT, Set.of(CharacterSheetView.EXPLORATION));
        Feature sun = backgroundWithDuplicateAndChoice(insight);
        Character c = acolyteWithPickAndReplacement(insight, arcana, sun);
        Long rowId = c.getBackgroundReplacements().get(0).getId();

        BackgroundDraftDTO same = chosen(acolyte);
        same.setReplacements(new ArrayList<>(List.of(skillReplacement(insight, arcana))));
        saveOk(c.getId(), same);

        assertThat(reload(c.getId()).getBackgroundReplacements()).singleElement()
                .satisfies(row -> assertThat(row.getId()).isEqualTo(rowId));
    }

    @Test
    void switchingRemovesTheOldPicksAndReplacements() {
        persistBackgrounds();
        SkillDefinition insight = persistSkill("Insight", Ability.WIS, Set.of(CharacterSheetView.EXPLORATION));
        SkillDefinition arcana = persistSkill("Arcana", Ability.INT, Set.of(CharacterSheetView.EXPLORATION));
        Feature sun = backgroundWithDuplicateAndChoice(insight);
        Character switched = acolyteWithPickAndReplacement(insight, arcana, sun);
        Character cleared = acolyteWithPickAndReplacement(insight, arcana, sun);

        // draft.picks null: "leave the picks alone" does not keep a gone background's.
        CharacterDraftDTO toSage = withBackground(sageDraft());
        assertThat(toSage.getPicks()).isNull();
        assertThat(update(switched.getId(), toSage).getStatusCode()).isEqualTo(HttpStatus.OK);
        CharacterDraftDTO toNone = withBackground(noBackground());
        assertThat(update(cleared.getId(), toNone).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(reload(switched.getId()).getPicks()).isEmpty();
        assertThat(reload(switched.getId()).getBackgroundReplacements()).isEmpty();
        assertThat(reload(cleared.getId()).getPicks()).isEmpty();
        assertThat(reload(cleared.getId()).getBackgroundReplacements()).isEmpty();
    }

    @Test
    void olderClientKeepsEverything() {
        persistBackgrounds();
        SkillDefinition insight = persistSkill("Insight", Ability.WIS, Set.of(CharacterSheetView.EXPLORATION));
        SkillDefinition arcana = persistSkill("Arcana", Ability.INT, Set.of(CharacterSheetView.EXPLORATION));
        Feature sun = backgroundWithDuplicateAndChoice(insight);
        Character c = acolyteWithPickAndReplacement(insight, arcana, sun);
        setGold(c.getId(), 4);

        // No background, and picks that omit the background's.
        for (boolean spellPicks : List.of(true, false)) {
            CharacterDraftDTO draft = valid();
            draft.setSpellPicks(spellPicks);
            draft.setPicks(new ArrayList<>());
            assertThat(update(c.getId(), draft).getStatusCode()).isEqualTo(HttpStatus.OK);

            Character after = reload(c.getId());
            assertThat(after.getLinkedBackground().getId()).isEqualTo(acolyte.getId());
            assertThat(after.getBackground()).isEqualTo("Acolyte");
            assertThat(after.getBackgroundReplacements()).hasSize(1);
            assertThat(after.getPicks()).singleElement()
                    .satisfies(pick -> assertThat(pick.getOptionFeature().getId()).isEqualTo(sun.getId()));
            assertThat(after.getGold()).isEqualTo(4);
            assertThat(rows(c.getId())).hasSize(6);
            entityManager.clear();
        }
    }

    // The rollback itself is proven on real transactions by
    // NativeCharacterRoundTripTest.tooManySpellsStoresNothing; here: items and
    // gold are not even reached, and the transaction is marked.
    @Test
    void rejectedSaveGrantsNothing() {
        persistBackgrounds();
        persistCasters();
        Spell[] seven = {listed("Alarm", 1, wizard), listed("Shield", 1, wizard), listed("Sleep", 1, wizard),
                listed("Grease", 1, wizard), listed("Web", 2, wizard), listed("Knock", 2, wizard), listed("Blur", 2, wizard)};
        entityManager.flush();
        CharacterDraftDTO base = casterDraft(spellEntry(wizard, 3));
        base.getAbilities().put(Ability.INT, 16);
        Character c = created(base);
        setGold(c.getId(), 9);

        CharacterDraftDTO draft = casterDraft(spellEntry(wizard, 3, seven));
        draft.getAbilities().put(Ability.INT, 16);
        draft.setBackground(acolyteDraft());
        ResponseEntity<?> response = service.update(campaign.getId(), player.getId(), c.getId(), draft);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(transactionIsRollbackOnly()).isTrue();
        assertThat(rows(c.getId())).isEmpty();
        assertThat(characterRepository.findById(c.getId()).orElseThrow().getGold()).isEqualTo(9);
    }

    @Test
    void backgroundFeaturesOnTheSheet() {
        persistBackgrounds();
        SkillDefinition insight = persistSkill("Insight", Ability.WIS, Set.of(CharacterSheetView.EXPLORATION));
        SkillDefinition arcana = persistSkill("Arcana", Ability.INT, Set.of(CharacterSheetView.EXPLORATION));
        Feature sun = backgroundWithDuplicateAndChoice(insight);
        Character c = acolyteWithPickAndReplacement(insight, arcana, sun);

        ResponseEntity<?> response = update(c.getId(), withBackground(chosen(acolyte)));

        CharacterDTO dto = (CharacterDTO) response.getBody();
        assertThat(dto.getBackgroundFeatures()).extracting(org.wolvitor.dtos.CharacterSheet.BackgroundFeatureDTO::getName,
                        org.wolvitor.dtos.CharacterSheet.BackgroundFeatureDTO::getDescription)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Temple Insight", "You read people."),
                        org.assertj.core.groups.Tuple.tuple("Order of the Sun", "Sunlit."));

        ResponseEntity<?> none = update(c.getId(), withBackground(noBackground()));
        assertThat(((CharacterDTO) none.getBody()).getBackgroundFeatures()).isEmpty();
    }

    @Test
    void editorDataOfAPdfOnlyBackgroundHasNoId() {
        Character c = created(valid());
        c.setBackground("Sailor");
        entityManager.flush();
        entityManager.clear();

        BackgroundDraftDTO background = load(player.getId(), c.getId()).getBackground();

        assertThat(background.getBackgroundId()).isNull();
        assertThat(background.getReplacements()).isEmpty();
        assertThat(background.getEquipmentItemIds()).isEmpty();
    }

    @Test
    void editorDataCarriesTheStoredBackgroundText() {
        Character c = created(valid());
        c.setBackground("Sailor");
        entityManager.flush();
        entityManager.clear();

        assertThat(load(player.getId(), c.getId()).getBackgroundText()).isEqualTo("Sailor");
    }
}
