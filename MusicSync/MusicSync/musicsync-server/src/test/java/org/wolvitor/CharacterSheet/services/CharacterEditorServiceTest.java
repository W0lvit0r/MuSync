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
@Import({CharacterEditorService.class, CharacterDraftValidator.class, SubclassCatalog.class,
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
}
