package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.services.SpeciesCatalog;
import org.wolvitor.Classes.services.SubclassCatalog;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.CharacterSheet.CatalogClassDTO;
import org.wolvitor.dtos.CharacterSheet.CatalogSpeciesDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterCatalogDTO;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.FeatureSelectionValue;
import org.wolvitor.dtos.CharacterSheet.CatalogSkillDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CharacterSheetView;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SizeEnum;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({CharacterCatalogService.class, SubclassCatalog.class, SpeciesCatalog.class})
class CharacterCatalogServiceTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private CharacterCatalogService service;

    private User dm;
    private User player;
    private User outsider;
    private Campaign campaignA;
    private Campaign campaignB;

    @BeforeEach
    void seed() {
        dm = entityManager.persist(new User(null, "DM", "dm@catalog-service.invalid", null, null, true, null));
        player = entityManager.persist(new User(null, "Player", "player@catalog-service.invalid", null, null, true, null));
        outsider = entityManager.persist(new User(null, "Out", "out@catalog-service.invalid", null, null, true, null));
        campaignA = entityManager.persist(new Campaign("Catalog A", "code-cat-a",
                new ArrayList<>(List.of(dm, player)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Catalog A", false)));
        campaignB = entityManager.persist(new Campaign("Catalog B", "code-cat-b",
                new ArrayList<>(List.of(outsider)), outsider, Collections.emptyList(),
                new SettingsEntity(null, "Catalog B", false)));
    }

    private CharacterClass persistClass(Long campaignId, String name, CharacterClass replaces) {
        CharacterClass cls = new CharacterClass(null, campaignId, name, new ArrayList<>());
        cls.setHitDie(Die.D10);
        cls.setReplacesClass(replaces);
        entityManager.persist(cls);
        return cls;
    }

    private Feature persistFeature(CharacterClass cls, String name, int level, FeatureKind kind) {
        Feature feature = new Feature();
        feature.setName(name);
        feature.setLevel(level);
        feature.setKind(kind);
        feature.setCharacterClass(cls);
        cls.getFeatures().add(feature);
        entityManager.persist(feature);
        return feature;
    }

    private Subclass persistSubclass(CharacterClass parent, Long campaignId, String name) {
        Subclass subclass = new Subclass(null, parent, campaignId, name);
        entityManager.persist(subclass);
        return subclass;
    }

    private CharacterCatalogDTO catalogFor(Campaign campaign, User user) {
        entityManager.flush();
        entityManager.clear();
        ResponseEntity<?> response = service.catalog(campaign.getId(), user.getId());
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return (CharacterCatalogDTO) response.getBody();
    }

    private static CatalogClassDTO named(CharacterCatalogDTO dto, String name) {
        return dto.getClasses().stream().filter(c -> c.getName().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void nonMemberGets403() {
        entityManager.flush();
        ResponseEntity<?> response = service.catalog(campaignA.getId(), outsider.getId());
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "only members of this campaign can create characters"));
    }

    @Test
    void unknownCampaignIs404() {
        assertThat(service.catalog(999_999L, player.getId()).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void listsGlobalsAndOwnHomebrewOnly() {
        persistClass(null, "Fighter", null);
        persistClass(campaignA.getId(), "Witch", null);
        persistClass(campaignB.getId(), "Other", null);

        CharacterCatalogDTO dto = catalogFor(campaignA, player);

        assertThat(dto.getClasses()).extracting(CatalogClassDTO::getName).containsExactly("Fighter", "Witch");
        assertThat(named(dto, "Fighter").isHomebrew()).isFalse();
        assertThat(named(dto, "Witch").isHomebrew()).isTrue();
        assertThat(named(dto, "Fighter").getHitDie()).isEqualTo(Die.D10);
    }

    @Test
    void classesAreGlobalsByNameThenOwnByName() {
        persistClass(campaignA.getId(), "Zealot", null);
        persistClass(null, "Wizard", null);
        persistClass(campaignA.getId(), "Alchemist", null);
        persistClass(null, "Bard", null);

        CharacterCatalogDTO dto = catalogFor(campaignA, player);

        assertThat(dto.getClasses()).extracting(CatalogClassDTO::getName)
                .containsExactly("Bard", "Wizard", "Alchemist", "Zealot");
    }

    @Test
    void replacedGlobalIsFlaggedNotHidden() {
        CharacterClass barbarian = persistClass(null, "Barbarian", null);
        CharacterClass homebrew = persistClass(campaignA.getId(), "Barbarian (Homebrew)", barbarian);

        CharacterCatalogDTO dto = catalogFor(campaignA, player);
        assertThat(dto.getClasses()).extracting(CatalogClassDTO::getName)
                .containsExactly("Barbarian", "Barbarian (Homebrew)");
        assertThat(named(dto, "Barbarian").getReplacedById()).isEqualTo(homebrew.getId());
        assertThat(named(dto, "Barbarian (Homebrew)").getReplacedById()).isNull();

        CharacterCatalogDTO other = catalogFor(campaignB, outsider);
        assertThat(other.getClasses()).extracting(CatalogClassDTO::getName).containsExactly("Barbarian");
        assertThat(named(other, "Barbarian").getReplacedById()).isNull();
    }

    @Test
    void subclassChoiceLevelComesFromTheSelectionFeature() {
        CharacterClass fighter = persistClass(null, "Fighter", null);
        persistFeature(fighter, "Martial Archetype", 3, FeatureKind.SUBCLASS_SELECTION);
        persistClass(null, "Commoner", null);

        CharacterCatalogDTO dto = catalogFor(campaignA, player);

        assertThat(named(dto, "Fighter").getSubclassChoiceLevel()).isEqualTo(3);
        assertThat(named(dto, "Commoner").getSubclassChoiceLevel()).isNull();
    }

    @Test
    void subclassesAreTheEffectiveSet() {
        CharacterClass fighter = persistClass(null, "Fighter", null);
        persistSubclass(fighter, null, "Champion");
        persistSubclass(fighter, campaignA.getId(), "Cavalier");
        persistSubclass(fighter, campaignB.getId(), "Secret");

        CharacterCatalogDTO dto = catalogFor(campaignA, player);

        assertThat(named(dto, "Fighter").getSubclasses()).extracting(s -> s.getName())
                .containsExactlyInAnyOrder("Champion", "Cavalier");
        assertThat(named(dto, "Fighter").getSubclasses()).filteredOn(s -> s.getName().equals("Cavalier"))
                .allMatch(s -> s.isHomebrew());
    }

    @Test
    void replacingHomebrewClassInheritsGlobalSubclasses() {
        CharacterClass fighter = persistClass(null, "Fighter", null);
        persistSubclass(fighter, null, "Champion");
        CharacterClass mine = persistClass(campaignA.getId(), "Fighter (Homebrew)", fighter);
        persistFeature(mine, "Archetype", 3, FeatureKind.SUBCLASS_SELECTION);

        CharacterCatalogDTO dto = catalogFor(campaignA, player);

        assertThat(named(dto, "Fighter (Homebrew)").getSubclasses()).extracting(s -> s.getName())
                .containsExactly("Champion");
    }

    @Test
    void speciesCarryParentSelectableAndSizes() {
        Species dwarf = new Species(null, null, null, "Dwarf");
        entityManager.persist(dwarf);
        Species hill = new Species(null, null, dwarf, "Hill Dwarf");
        hill.getSizes().add(SizeEnum.MEDIUM);
        entityManager.persist(hill);
        dwarf.getSubspecies().add(hill);
        Species homebrew = new Species(null, campaignA.getId(), null, "Gnoll");
        entityManager.persist(homebrew);
        Species foreign = new Species(null, campaignB.getId(), null, "Foreign");
        entityManager.persist(foreign);

        CharacterCatalogDTO dto = catalogFor(campaignA, player);

        assertThat(dto.getSpecies()).extracting(CatalogSpeciesDTO::getName)
                .containsExactly("Dwarf", "Hill Dwarf", "Gnoll");
        CatalogSpeciesDTO parent = dto.getSpecies().get(0);
        CatalogSpeciesDTO leaf = dto.getSpecies().get(1);
        assertThat(parent.isSelectable()).isFalse();
        assertThat(parent.getParentId()).isNull();
        assertThat(leaf.isSelectable()).isTrue();
        assertThat(leaf.getParentId()).isEqualTo(parent.getId());
        assertThat(leaf.getSizes()).containsExactly(SizeEnum.MEDIUM);
        assertThat(leaf.isHomebrew()).isFalse();
        assertThat(dto.getSpecies().get(2).isHomebrew()).isTrue();
    }

    @Test
    void featuresAreMapped() {
        CharacterClass fighter = persistClass(null, "Fighter", null);
        persistFeature(fighter, "Second Wind", 1, FeatureKind.GRANTED);

        CharacterCatalogDTO dto = catalogFor(campaignA, player);

        assertThat(named(dto, "Fighter").getFeatures()).singleElement().satisfies(f -> {
            assertThat(f.getName()).isEqualTo("Second Wind");
            assertThat(f.getLevel()).isEqualTo(1);
            assertThat(f.getKind()).isEqualTo(FeatureKind.GRANTED);
        });
    }

    private SkillDefinition persistSkill(String name, Set<CharacterSheetView> views) {
        SkillDefinition def = new SkillDefinition();
        def.setName(name);
        def.setMainAbility(Ability.STR);
        def.getViews().addAll(views);
        return entityManager.persist(def);
    }

    @Test
    void skillsAreTheStandardOnes() {
        SkillDefinition stealth = persistSkill("Stealth", Set.of(CharacterSheetView.EXPLORATION));
        SkillDefinition athletics = persistSkill("Athletics", Set.of(CharacterSheetView.COMBAT));
        persistSkill("Basket Weaving", Set.of());

        CharacterCatalogDTO dto = catalogFor(campaignA, player);

        assertThat(dto.getSkills()).extracting(CatalogSkillDTO::getName).containsExactly("Athletics", "Stealth");
        assertThat(dto.getSkills()).extracting(CatalogSkillDTO::getId)
                .containsExactly(athletics.getId(), stealth.getId());
    }

    @Test
    void proficiencyChoiceFieldsAreMapped() {
        SkillDefinition athletics = persistSkill("Athletics", Set.of(CharacterSheetView.COMBAT));
        CharacterClass rogue = persistClass(null, "Rogue", null);
        Feature expertise = persistFeature(rogue, "Expertise", 1, FeatureKind.CHOICE);
        expertise.setSelectionType(SelectionType.PROFICIENCY);
        expertise.setProficiencyCategory(ProficiencyCategory.SKILL);
        expertise.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        expertise.setClassScope(ClassScope.FIRST_CLASS);
        expertise.setRequiresProficiency(true);
        expertise.getAllowedValues().add(FeatureSelectionValue.skill(expertise, athletics));
        Feature tools = persistFeature(rogue, "Tools", 2, FeatureKind.CHOICE);
        tools.setSelectionType(SelectionType.PROFICIENCY);
        tools.setProficiencyCategory(ProficiencyCategory.TOOL);
        tools.getAllowedValues().add(FeatureSelectionValue.value(tools, "THIEVES_TOOLS"));

        CharacterCatalogDTO dto = catalogFor(campaignA, player);

        List<FeatureDTO> features = named(dto, "Rogue").getFeatures();
        assertThat(features.get(0)).satisfies(f -> {
            assertThat(f.getProficiencyLevel()).isEqualTo(ProficencyLevel.EXPERTISE);
            assertThat(f.getClassScope()).isEqualTo(ClassScope.FIRST_CLASS);
            assertThat(f.isRequiresProficiency()).isTrue();
            assertThat(f.getAllowedSkillIds()).containsExactly(athletics.getId());
            assertThat(f.getAllowedValues()).isEmpty();
        });
        assertThat(features.get(1)).satisfies(f -> {
            assertThat(f.getAllowedValues()).containsExactly("THIEVES_TOOLS");
            assertThat(f.getAllowedSkillIds()).isEmpty();
            assertThat(f.isRequiresProficiency()).isFalse();
        });
    }
}
