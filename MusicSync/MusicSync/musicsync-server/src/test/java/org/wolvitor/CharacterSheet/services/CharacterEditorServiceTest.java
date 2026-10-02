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
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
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
import org.wolvitor.dtos.CharacterSheet.CharacterEditorDTO;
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

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({CharacterEditorService.class, org.wolvitor.Inventory.services.CharacterInventoryService.class, CharacterDraftValidator.class, CharacterPickValidator.class, SubclassCatalog.class,
        SpeciesCatalog.class, SpeciesLinker.class, CharacterDtoAssembler.class, SheetCalculator.class})
class CharacterEditorServiceTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private CharacterEditorService service;
    @Autowired
    private CharacterRepository characterRepository;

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
        dm = entityManager.persist(new User(null, "DM", "dm@editor-service.invalid", null, null, true, null));
        player = entityManager.persist(new User(null, "Player", "player@editor-service.invalid", null, null, true, null));
        outsider = entityManager.persist(new User(null, "Out", "out@editor-service.invalid", null, null, true, null));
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

    // A created character with one row of every adjustment kind, plus one
    // player-made MANUAL row on the same character.
    private Character importedCharacter() {
        persistSkill("Stealth", Ability.DEX, Set.of(CharacterSheetView.EXPLORATION));
        entityManager.flush();
        Character c = created(valid());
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
}
