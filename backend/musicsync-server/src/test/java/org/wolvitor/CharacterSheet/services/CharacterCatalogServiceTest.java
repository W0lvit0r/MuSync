package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.BackgroundEquipment;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.dtos.Backgrounds.BackgroundItemDTO;
import org.wolvitor.dtos.CharacterSheet.CatalogBackgroundDTO;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.FeatPrerequisite;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.services.FeatCatalog;
import org.wolvitor.dtos.CharacterSheet.CatalogFeatDTO;
import org.wolvitor.dtos.CharacterSheet.CatalogSubclassDTO;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.FeatPrerequisiteType;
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
import org.wolvitor.enums.SpellSchool;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellList;
import org.wolvitor.dtos.CharacterSheet.CatalogSpellDTO;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.springframework.test.context.TestPropertySource;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.dtos.CharacterSheet.CatalogSpellLimitDTO;
import org.wolvitor.dtos.Spells.SpellDTO;
import org.wolvitor.enums.PreparedFormula;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({CharacterCatalogService.class, SubclassCatalog.class, SpeciesCatalog.class, FeatCatalog.class,
        org.wolvitor.Classes.services.BackgroundCatalog.class,
        org.wolvitor.Spells.services.ClassSpellLists.class, SpellSlotCalculator.class,
        CasterProgressionResolver.class, ClassSpellRules.class, SpellBudgetCalculator.class})
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class CharacterCatalogServiceTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private EntityManagerFactory entityManagerFactory;
    @Autowired
    private CharacterCatalogService service;
    @Autowired
    private ClassSpellRules classSpellRules;

    private User dm;
    private User player;
    private User outsider;
    private Campaign campaignA;
    private Campaign campaignB;

    @BeforeEach
    void seed() {
        dm = entityManager.persist(new User(null, "DM", "dm@catalog-service.invalid", null, null, true, null, null));
        player = entityManager.persist(new User(null, "Player", "player@catalog-service.invalid", null, null, true, null, null));
        outsider = entityManager.persist(new User(null, "Out", "out@catalog-service.invalid", null, null, true, null, null));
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

    // ---- character creation B2b Task 7: feats, spellcaster flags ----

    private Feat persistFeat(Long campaignId, String name) {
        Feat feat = new Feat(null, campaignId, name);
        return entityManager.persist(feat);
    }

    @Test
    void featsAreTheVisibleOnes() {
        Feat grappler = new Feat(null, null, "Grappler");
        grappler.setDescription("Hold them.");
        FeatPrerequisite strength = new FeatPrerequisite(null, grappler, 0, FeatPrerequisiteType.MIN_ABILITY);
        strength.setValue(13);
        strength.getAbilities().add(Ability.STR);
        grappler.getPrerequisites().add(strength);
        Feature focus = new Feature();
        focus.setName("Focus");
        focus.setLevel(1);
        focus.setKind(FeatureKind.CHOICE);
        focus.setSelectionType(SelectionType.OPTIONS);
        grappler.adopt(focus);
        grappler.getFeatures().add(focus);
        Feature pin = new Feature();
        pin.setName("Pin");
        pin.setLevel(1);
        pin.setKind(FeatureKind.OPTION);
        pin.setParentFeature(focus);
        focus.getOptions().add(pin);
        entityManager.persist(grappler);
        Feat mine = persistFeat(campaignA.getId(), "Brewer");
        mine.setRepeatable(true);
        persistFeat(campaignB.getId(), "Secret Feat");

        CharacterCatalogDTO dto = catalogFor(campaignA, player);

        assertThat(dto.getFeats()).extracting(CatalogFeatDTO::getName).containsExactly("Grappler", "Brewer");
        CatalogFeatDTO global = dto.getFeats().get(0);
        assertThat(global.getId()).isEqualTo(grappler.getId());
        assertThat(global.isHomebrew()).isFalse();
        assertThat(global.getDescription()).isEqualTo("Hold them.");
        assertThat(global.isRepeatable()).isFalse();
        assertThat(global.getPrerequisites()).singleElement().satisfies(p -> {
            assertThat(p.getType()).isEqualTo(FeatPrerequisiteType.MIN_ABILITY);
            assertThat(p.getValue()).isEqualTo(13);
            assertThat(p.getAbilities()).containsExactly(Ability.STR);
        });
        assertThat(global.getFeatures()).singleElement().satisfies(f -> {
            assertThat(f.getName()).isEqualTo("Focus");
            assertThat(f.getOptions()).extracting(FeatureDTO::getName).containsExactly("Pin");
        });
        CatalogFeatDTO homebrew = dto.getFeats().get(1);
        assertThat(homebrew.isHomebrew()).isTrue();
        assertThat(homebrew.isRepeatable()).isTrue();
        assertThat(homebrew.getPrerequisites()).isEmpty();
        assertThat(homebrew.getFeatures()).isEmpty();
    }

    private Spell persistSpell(Long campaignId, String name, int level) {
        Spell spell = new Spell();
        spell.setCampaignId(campaignId);
        spell.setName(name);
        spell.setLevel(level);
        spell.setSchool(SpellSchool.EVOCATION);
        entityManager.persist(spell);
        return spell;
    }

    @SuppressWarnings("unchecked")
    private List<CatalogSpellDTO> spellsFor(Campaign campaign, User user) {
        entityManager.flush();
        entityManager.clear();
        ResponseEntity<?> response = service.spells(campaign.getId(), user.getId());
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return (List<CatalogSpellDTO>) response.getBody();
    }

    @Test
    void spellListIsForMembersOnly() {
        assertThat(service.spells(campaignA.getId(), outsider.getId()).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(service.spells(-1L, player.getId()).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void spellListCarriesGlobalsAndOwnHomebrew() {
        persistSpell(null, "Fire Bolt", 0);
        persistSpell(campaignA.getId(), "Frost Lance", 2);
        persistSpell(campaignB.getId(), "Their Spell", 1);
        persistSpell(null, "Bless", 1);

        List<CatalogSpellDTO> spells = spellsFor(campaignA, player);

        assertThat(spells).extracting(CatalogSpellDTO::getName)
                .containsExactly("Fire Bolt", "Bless", "Frost Lance");
        assertThat(spells).extracting(CatalogSpellDTO::isHomebrew).containsExactly(false, false, true);
        assertThat(spells.get(0).getSchool()).isEqualTo(SpellSchool.EVOCATION);
    }

    @Test
    void spellListCarriesClassIds() {
        CharacterClass wizard = persistClass(null, "Wizard", null);
        CharacterClass arcanist = persistClass(campaignA.getId(), "Arcanist", wizard);
        CharacterClass cleric = persistClass(null, "Cleric", null);
        Spell fireBolt = persistSpell(null, "Fire Bolt", 0);
        Spell frostLance = persistSpell(campaignA.getId(), "Frost Lance", 2);
        Spell orphan = persistSpell(null, "Orphan", 5);
        fireBolt.getCastingClasses().add(wizard);
        entityManager.persist(new SpellList(null, campaignA.getId(), "Cleric list",
                new ArrayList<>(List.of(cleric)), new ArrayList<>(List.of(frostLance))));

        List<CatalogSpellDTO> spells = spellsFor(campaignA, player);

        assertThat(spells.stream().filter(s -> s.getName().equals("Fire Bolt")).findFirst().orElseThrow()
                .getClassIds()).containsExactlyInAnyOrder(wizard.getId(), arcanist.getId());
        assertThat(spells.stream().filter(s -> s.getName().equals("Frost Lance")).findFirst().orElseThrow()
                .getClassIds()).containsExactly(cleric.getId());
        assertThat(spells.stream().filter(s -> s.getName().equals("Orphan")).findFirst().orElseThrow()
                .getClassIds()).isEmpty();
    }

    @Test
    void spellcasterFlags() {
        CharacterClass wizard = persistClass(null, "Wizard", null);
        wizard.setCasterProgression(CasterProgression.FULL);
        CharacterClass fighter = persistClass(null, "Fighter", null);
        fighter.setCasterProgression(CasterProgression.NONE);
        persistClass(null, "Commoner", null);
        Subclass knight = persistSubclass(fighter, null, "Eldritch Knight");
        knight.setCasterProgression(CasterProgression.THIRD);
        persistSubclass(fighter, null, "Champion");
        Species gnome = new Species(null, null, null, "Gnome");
        gnome.getSpellcastingAbilities().add(Ability.INT);
        entityManager.persist(gnome);
        entityManager.persist(new Species(null, null, null, "Human"));

        CharacterCatalogDTO dto = catalogFor(campaignA, player);

        assertThat(named(dto, "Wizard").isSpellcaster()).isTrue();
        assertThat(named(dto, "Fighter").isSpellcaster()).isFalse();
        assertThat(named(dto, "Commoner").isSpellcaster()).isFalse();
        assertThat(named(dto, "Fighter").getSubclasses())
                .extracting(CatalogSubclassDTO::getName, CatalogSubclassDTO::isSpellcaster)
                .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("Eldritch Knight", true),
                        org.assertj.core.groups.Tuple.tuple("Champion", false));
        assertThat(dto.getSpecies()).extracting(CatalogSpeciesDTO::getName, CatalogSpeciesDTO::isSpellcaster)
                .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("Gnome", true),
                        org.assertj.core.groups.Tuple.tuple("Human", false));
    }

    // ---- character creation B3b Task 4: spell numbers, concentration, detail ----

    private CharacterClass persistCaster(String name, String sourceKey, CasterProgression progression,
                                         Ability ability) {
        CharacterClass cls = persistClass(null, name, null);
        cls.setSourceKey(sourceKey);
        cls.setCasterProgression(progression);
        cls.setSpellcastingAbility(ability);
        return cls;
    }

    private ClassSpellBudget persistRow(CharacterClass cls, Subclass subclass, int level, Integer cantrips,
                                        Integer spells) {
        ClassSpellBudget row = new ClassSpellBudget(null, cls, level, cantrips, spells);
        row.setSubclass(subclass);
        return entityManager.persist(row);
    }

    private static CatalogSpellLimitDTO limitAt(List<CatalogSpellLimitDTO> limits, int level) {
        return limits.stream().filter(l -> l.getLevel() == level).findFirst().orElseThrow();
    }

    private static void assertLimit(CatalogSpellLimitDTO limit, Integer cantrips, Integer spells, int maxLevel) {
        assertThat(limit.getCantrips()).isEqualTo(cantrips);
        assertThat(limit.getSpells()).isEqualTo(spells);
        assertThat(limit.getMaxSpellLevel()).isEqualTo(maxLevel);
    }

    @Test
    void casterClassCarriesTwentyLimitRows() {
        CharacterClass wizard = persistCaster("Wizard", "wizard", CasterProgression.FULL, Ability.INT);
        persistRow(wizard, null, 1, 3, null);
        persistRow(wizard, null, 5, 4, null);

        CatalogClassDTO dto = named(catalogFor(campaignA, player), "Wizard");

        assertThat(dto.getPreparedFormula()).isEqualTo(PreparedFormula.LEVEL);
        assertThat(dto.getSpellcastingAbility()).isEqualTo(Ability.INT);
        assertThat(dto.getSpellLimits()).hasSize(20);
        assertThat(dto.getSpellLimits()).extracting(CatalogSpellLimitDTO::getLevel)
                .containsExactlyElementsOf(java.util.stream.IntStream.rangeClosed(1, 20).boxed().toList());
        assertLimit(limitAt(dto.getSpellLimits(), 1), 3, null, 1);
        assertLimit(limitAt(dto.getSpellLimits(), 5), 4, null, 3);
        assertLimit(limitAt(dto.getSpellLimits(), 2), null, null, 1);
    }

    @Test
    void knownCasterCarriesItsSpells() {
        CharacterClass bard = persistCaster("Bard", "bard", CasterProgression.FULL, Ability.CHA);
        persistRow(bard, null, 3, 2, 6);

        CatalogClassDTO dto = named(catalogFor(campaignA, player), "Bard");

        assertThat(dto.getPreparedFormula()).isEqualTo(PreparedFormula.NONE);
        assertLimit(limitAt(dto.getSpellLimits(), 3), 2, 6, 2);
    }

    @Test
    void nonCasterCarriesNoRows() {
        CharacterClass fighter = persistClass(null, "Fighter", null);
        fighter.setCasterProgression(CasterProgression.NONE);
        persistRow(fighter, null, 3, 1, 1);
        persistClass(null, "Commoner", null);

        CharacterCatalogDTO dto = catalogFor(campaignA, player);

        assertThat(named(dto, "Fighter").getSpellLimits()).isEmpty();
        assertThat(named(dto, "Fighter").getPreparedFormula()).isEqualTo(PreparedFormula.NONE);
        assertThat(named(dto, "Commoner").getSpellLimits()).isEmpty();
    }

    @Test
    void castingSubclassCarriesItsOwnRowsAndListClass() {
        CharacterClass wizard = persistCaster("Wizard", "wizard", CasterProgression.FULL, Ability.INT);
        CharacterClass fighter = persistClass(null, "Fighter", null);
        fighter.setCasterProgression(CasterProgression.NONE);
        Subclass knight = persistSubclass(fighter, null, "Eldritch Knight");
        knight.setCasterProgression(CasterProgression.THIRD);
        knight.setSpellcastingAbility(Ability.INT);
        knight.setSpellListClass(wizard);
        persistSubclass(fighter, null, "Champion");
        persistRow(fighter, knight, 3, 2, 3);
        persistRow(fighter, null, 3, 9, 9);
        persistRow(fighter, null, 4, 8, 7);
        persistRow(wizard, null, 3, 3, null);
        persistRow(wizard, null, 5, 4, null);

        CatalogClassDTO dto = named(catalogFor(campaignA, player), "Fighter");

        CatalogSubclassDTO ek = dto.getSubclasses().stream()
                .filter(s -> s.getName().equals("Eldritch Knight")).findFirst().orElseThrow();
        assertThat(ek.getSpellListClassId()).isEqualTo(wizard.getId());
        assertThat(ek.getSpellcastingAbility()).isEqualTo(Ability.INT);
        assertThat(ek.getPreparedFormula()).isEqualTo(PreparedFormula.NONE);
        assertThat(ek.getSpellLimits()).hasSize(20);
        assertLimit(limitAt(ek.getSpellLimits(), 3), 2, 3, 1);
        // No subclass row at this level: the parent class's own row, as the
        // server enforces it (ClassSpellRules.budgetRow) -- never the spell
        // list class's.
        assertLimit(limitAt(ek.getSpellLimits(), 4), 8, 7, 1);
        // No row of either at this level: unknown.
        assertLimit(limitAt(ek.getSpellLimits(), 5), null, null, 1);
        CatalogSubclassDTO other = dto.getSubclasses().stream()
                .filter(s -> s.getName().equals("Champion")).findFirst().orElseThrow();
        assertThat(other.getSpellLimits()).isEmpty();
        assertThat(other.getSpellListClassId()).isNull();
    }

    // A class's own rows are the rows with no subclass, even at the level a
    // subclass of it has a row for.
    @Test
    void classRowsIgnoreASubclassRowOfTheSameLevel() {
        CharacterClass cleric = persistCaster("Cleric", "cleric", CasterProgression.FULL, Ability.WIS);
        Subclass domain = persistSubclass(cleric, null, "Odd Domain");
        domain.setCasterProgression(CasterProgression.THIRD);
        persistRow(cleric, domain, 3, 7, 7);
        persistRow(cleric, null, 3, 3, null);

        CatalogClassDTO dto = named(catalogFor(campaignA, player), "Cleric");

        assertLimit(limitAt(dto.getSpellLimits(), 3), 3, null, 2);
        assertLimit(limitAt(dto.getSubclasses().get(0).getSpellLimits(), 3), 7, null, 1);
    }

    @Test
    void aNonCastingSubclassOfAFormulaClassCarriesTheClassFormula() {
        CharacterClass cleric = persistCaster("Cleric", "cleric", CasterProgression.FULL, Ability.WIS);
        persistSubclass(cleric, null, "Life Domain");

        CatalogSubclassDTO sub = named(catalogFor(campaignA, player), "Cleric").getSubclasses().get(0);

        assertThat(sub.getPreparedFormula()).isEqualTo(PreparedFormula.LEVEL);
        assertThat(sub.getSpellLimits()).isEmpty();
    }

    // ---- whole-branch review: a subclass's rows are what the server enforces ----

    private static CatalogSubclassDTO subclassNamed(CatalogClassDTO dto, String name) {
        return dto.getSubclasses().stream().filter(s -> s.getName().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void castingSubclassWithoutARowFallsBackToTheClassRow() {
        CharacterClass ranger = persistCaster("Ranger", "ranger", CasterProgression.HALF, Ability.WIS);
        persistRow(ranger, null, 3, 2, 3);
        persistRow(ranger, null, 5, 2, 4);
        Subclass sage = persistSubclass(ranger, null, "Sage");
        sage.setCasterProgression(CasterProgression.FULL);

        CatalogSubclassDTO sub = subclassNamed(named(catalogFor(campaignA, player), "Ranger"), "Sage");

        assertThat(sub.getSpellLimits()).hasSize(20);
        // The class's numbers, the highest level of the SUBCLASS's progression
        // (a half caster casts level 1 at 3 and level 2 at 5).
        assertLimit(limitAt(sub.getSpellLimits(), 3), 2, 3, 2);
        assertLimit(limitAt(sub.getSpellLimits(), 5), 2, 4, 3);
        assertLimit(limitAt(sub.getSpellLimits(), 4), null, null, 2);
    }

    @Test
    void subclassSetToNoCastingGetsRowsWithMaxLevelZero() {
        CharacterClass bard = persistCaster("Bard", "bard", CasterProgression.FULL, Ability.CHA);
        persistRow(bard, null, 3, 2, 6);
        Subclass mute = persistSubclass(bard, null, "College of Silence");
        mute.setCasterProgression(CasterProgression.NONE);

        CatalogSubclassDTO sub = subclassNamed(named(catalogFor(campaignA, player), "Bard"), "College of Silence");

        assertThat(sub.isSpellcaster()).isFalse();
        assertThat(sub.getSpellLimits()).hasSize(20);
        assertThat(sub.getSpellLimits()).allSatisfy(l -> assertThat(l.getMaxSpellLevel()).isZero());
        assertLimit(limitAt(sub.getSpellLimits(), 3), 2, 6, 0);
    }

    @Test
    void subclassWithoutItsOwnProgressionOrRowsHasNoRows() {
        CharacterClass bard = persistCaster("Bard", "bard", CasterProgression.FULL, Ability.CHA);
        persistRow(bard, null, 3, 2, 6);
        persistSubclass(bard, null, "College of Lore");

        CatalogSubclassDTO sub = subclassNamed(named(catalogFor(campaignA, player), "Bard"), "College of Lore");

        assertThat(sub.getSpellLimits()).isEmpty();
    }

    @Test
    void nonCastingSubclassWithOwnRowsGetsRows() {
        CharacterClass bard = persistCaster("Bard", "bard", CasterProgression.FULL, Ability.CHA);
        persistRow(bard, null, 3, 2, 6);
        persistRow(bard, null, 4, 3, 7);
        Subclass lore = persistSubclass(bard, null, "College of Lore");
        persistRow(bard, lore, 3, 1, 2);

        CatalogSubclassDTO sub = subclassNamed(named(catalogFor(campaignA, player), "Bard"), "College of Lore");

        assertThat(sub.isSpellcaster()).isFalse();
        assertThat(sub.getSpellLimits()).hasSize(20);
        // Its own row where it has one, the class's elsewhere; the class's
        // progression (it has none of its own).
        assertLimit(limitAt(sub.getSpellLimits(), 3), 1, 2, 2);
        assertLimit(limitAt(sub.getSpellLimits(), 4), 3, 7, 2);
    }

    // The catalogue's numbers for a class, subclass and level are the ones the
    // server enforces for a class entry of that class, subclass and level.
    @Test
    void catalogueNumbersAreTheServersNumbers() {
        CharacterClass bard = persistCaster("Bard", "bard", CasterProgression.FULL, Ability.CHA);
        persistRow(bard, null, 3, 2, 6);
        persistRow(bard, null, 4, 3, 7);
        Subclass lore = persistSubclass(bard, null, "College of Lore");
        persistRow(bard, lore, 3, 1, 2);
        Subclass mute = persistSubclass(bard, null, "College of Silence");
        mute.setCasterProgression(CasterProgression.NONE);
        Subclass plain = persistSubclass(bard, null, "College of Valor");
        CharacterClass cleric = persistCaster("Cleric", "cleric", CasterProgression.FULL, Ability.WIS);
        persistRow(cleric, null, 4, 4, null);
        Subclass domain = persistSubclass(cleric, null, "Odd Domain");
        domain.setCasterProgression(CasterProgression.THIRD);
        persistRow(cleric, domain, 3, 7, 7);
        CharacterClass fighter = persistClass(null, "Fighter", null);
        fighter.setCasterProgression(CasterProgression.NONE);
        persistRow(fighter, null, 4, 8, 7);
        Subclass knight = persistSubclass(fighter, null, "Eldritch Knight");
        knight.setCasterProgression(CasterProgression.THIRD);
        persistRow(fighter, knight, 3, 2, 3);

        CharacterCatalogDTO dto = catalogFor(campaignA, player);

        assertAgrees(dto, bard, lore, 3);
        assertAgrees(dto, bard, lore, 4);
        assertAgrees(dto, bard, lore, 5);
        assertAgrees(dto, bard, mute, 3);
        assertAgrees(dto, bard, plain, 4);
        assertAgrees(dto, cleric, domain, 3);
        assertAgrees(dto, cleric, domain, 4);
        assertAgrees(dto, fighter, knight, 3);
        assertAgrees(dto, fighter, knight, 4);
        assertAgrees(dto, fighter, knight, 7);
    }

    private void assertAgrees(CharacterCatalogDTO dto, CharacterClass cls, Subclass subclass, int level) {
        CatalogClassDTO classDto = named(dto, cls.getName());
        CatalogSubclassDTO subDto = subclassNamed(classDto, subclass.getName());
        // As the client reads it: the subclass's rows, the class's when it has none.
        List<CatalogSpellLimitDTO> rows = subDto.getSpellLimits().isEmpty()
                ? classDto.getSpellLimits() : subDto.getSpellLimits();
        org.wolvitor.CharacterSheet.entities.Class entry = new org.wolvitor.CharacterSheet.entities.Class();
        entry.setLinkedClass(cls);
        entry.setLinkedSubclass(subclass);
        entry.setLevel(level);
        ClassSpellRules.Limits server = classSpellRules.tableLimits(entry);
        String what = cls.getName() + " / " + subclass.getName() + " " + level;
        assertThat(limitAt(rows, level).getCantrips()).as(what + " cantrips").isEqualTo(server.cantrips());
        assertThat(limitAt(rows, level).getSpells()).as(what + " spells").isEqualTo(server.spells());
        assertThat(limitAt(rows, level).getMaxSpellLevel()).as(what + " highest level")
                .isEqualTo(server.maxSpellLevel());
    }

    @Test
    void customCasterWithoutRowsHasNullNumbers() {
        persistCaster("Witch", null, CasterProgression.HALF, Ability.WIS);

        CatalogClassDTO dto = named(catalogFor(campaignA, player), "Witch");

        assertThat(dto.getPreparedFormula()).isEqualTo(PreparedFormula.NONE);
        assertThat(dto.getSpellLimits()).hasSize(20);
        assertThat(dto.getSpellLimits()).allSatisfy(l -> {
            assertThat(l.getCantrips()).isNull();
            assertThat(l.getSpells()).isNull();
        });
        assertThat(limitAt(dto.getSpellLimits(), 5).getMaxSpellLevel()).isEqualTo(2);
    }

    // The tables are read once for the whole catalogue, not once per class or
    // per level.
    @Test
    void theCatalogueStatementCountDoesNotGrowWithTheCastingClasses() {
        long small = catalogStatementsAfter(1);
        long large = catalogStatementsAfter(6);

        assertThat(large).isEqualTo(small);
        // Measured on H2: 17 statements: 13, the two budget reads, the two background lists.
        assertThat(large).isEqualTo(17);
    }

    private int seeded;

    private long catalogStatementsAfter(int casters) {
        for (int i = 0; i < casters; i++) {
            CharacterClass cls = persistCaster("Caster " + seeded, "caster-" + seeded,
                    CasterProgression.FULL, Ability.INT);
            persistRow(cls, null, 1, 2, 3);
            Subclass sub = persistSubclass(cls, null, "Sub " + seeded);
            sub.setCasterProgression(CasterProgression.THIRD);
            persistRow(cls, sub, 3, 1, 1);
            seeded++;
        }
        entityManager.flush();
        entityManager.clear();
        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        assertThat(service.catalog(campaignA.getId(), player.getId()).getStatusCode()).isEqualTo(HttpStatus.OK);
        long statements = statistics.getPrepareStatementCount();
        entityManager.clear();
        return statements;
    }

    @Test
    void spellListCarriesConcentration() {
        Spell bless = persistSpell(null, "Bless", 1);
        bless.setConcentration(true);
        persistSpell(null, "Fire Bolt", 0);

        List<CatalogSpellDTO> spells = spellsFor(campaignA, player);

        assertThat(spells).extracting(CatalogSpellDTO::getName, CatalogSpellDTO::isConcentration)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Fire Bolt", false),
                        org.assertj.core.groups.Tuple.tuple("Bless", true));
    }

    @Test
    void memberGetsAGlobalSpellAndTheCampaignsHomebrewSpell() {
        Spell global = persistSpell(null, "Fire Bolt", 0);
        Spell homebrew = persistSpell(campaignA.getId(), "Frost Lance", 2);
        entityManager.flush();
        entityManager.clear();

        ResponseEntity<?> first = service.spell(campaignA.getId(), player.getId(), global.getId());
        ResponseEntity<?> second = service.spell(campaignA.getId(), player.getId(), homebrew.getId());

        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((SpellDTO) first.getBody()).getName()).isEqualTo("Fire Bolt");
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((SpellDTO) second.getBody()).getName()).isEqualTo("Frost Lance");
        assertThat(((SpellDTO) second.getBody()).getCampaignId()).isEqualTo(campaignA.getId());
    }

    @Test
    void anotherCampaignsHomebrewSpellIs404() {
        Spell theirs = persistSpell(campaignB.getId(), "Their Spell", 1);
        entityManager.flush();

        assertThat(service.spell(campaignA.getId(), player.getId(), theirs.getId()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void unknownSpellIs404() {
        assertThat(service.spell(campaignA.getId(), player.getId(), 999_999L).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void spellDetailIsForMembersOnly() {
        Spell global = persistSpell(null, "Fire Bolt", 0);
        entityManager.flush();

        assertThat(service.spell(campaignA.getId(), outsider.getId(), global.getId()).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(service.spell(-1L, player.getId(), global.getId()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    // ---- backgrounds (Part C2) ---------------------------------------------

    private Background persistBackground(Long campaignId, String name, int gold) {
        Background background = new Background();
        background.setCampaignId(campaignId);
        background.setName(name);
        background.setDescription(name + " text");
        background.setGold(gold);
        entityManager.persist(background);
        Feature part = new Feature();
        part.setName(name + " Part");
        part.setLevel(1);
        part.setKind(FeatureKind.GRANTED);
        background.adopt(part);
        background.getFeatures().add(part);
        entityManager.persist(part);
        return background;
    }

    private CatalogItem persistItem(String name) {
        CatalogItem item = new CatalogItem();
        item.setName(name);
        item.setCategory(ItemCategory.values()[0]);
        return entityManager.persist(item);
    }

    private void persistRow(Background background, int position, int quantity, String label, CatalogItem... items) {
        BackgroundEquipment row = new BackgroundEquipment();
        row.setBackground(background);
        row.setPosition(position);
        row.setQuantity(quantity);
        row.setLabel(label);
        row.setItems(new ArrayList<>(List.of(items)));
        background.getEquipment().add(row);
        entityManager.persist(row);
    }

    @Test
    void membersReadBackgrounds() {
        Background own = persistBackground(campaignA.getId(), "Own", 7);
        persistBackground(campaignB.getId(), "Foreign", 1);
        Background global = persistBackground(null, "Acolyte", 15);
        CatalogItem robes = persistItem("Robes");
        CatalogItem dice = persistItem("Dice");
        CatalogItem cards = persistItem("Cards");
        persistRow(global, 1, 1, "a game", dice, cards);
        persistRow(global, 0, 2, null, robes);

        CharacterCatalogDTO dto = catalogFor(campaignA, player);

        assertThat(dto.getBackgrounds()).extracting(CatalogBackgroundDTO::getId)
                .containsExactly(global.getId(), own.getId());
        CatalogBackgroundDTO acolyte = dto.getBackgrounds().get(0);
        assertThat(acolyte.getName()).isEqualTo("Acolyte");
        assertThat(acolyte.isHomebrew()).isFalse();
        assertThat(acolyte.getDescription()).isEqualTo("Acolyte text");
        assertThat(acolyte.getGold()).isEqualTo(15);
        assertThat(acolyte.getFeatures()).extracting(FeatureDTO::getName).containsExactly("Acolyte Part");
        assertThat(acolyte.getEquipment()).extracting(CatalogBackgroundDTO.EquipmentRow::getQuantity)
                .containsExactly(2, 1);
        assertThat(acolyte.getEquipment().get(0).getItems()).extracting(BackgroundItemDTO::getName)
                .containsExactly("Robes");
        CatalogBackgroundDTO.EquipmentRow choice = acolyte.getEquipment().get(1);
        assertThat(choice.getLabel()).isEqualTo("a game");
        assertThat(choice.getItems()).extracting(BackgroundItemDTO::getId)
                .containsExactly(dice.getId(), cards.getId());
        assertThat(dto.getBackgrounds().get(1).isHomebrew()).isTrue();
    }

    @Test
    void theCatalogueStatementCountDoesNotGrowWithTheBackgrounds() {
        long small = catalogStatementsAfterBackgrounds(1);
        long large = catalogStatementsAfterBackgrounds(6);

        assertThat(large).isEqualTo(small);
    }

    private long catalogStatementsAfterBackgrounds(int count) {
        for (int i = 0; i < count; i++) {
            Background background = persistBackground(null, "Background " + seeded, 1);
            persistRow(background, 0, 1, null, persistItem("Item " + seeded + "a"), persistItem("Item " + seeded + "b"));
            persistRow(background, 1, 1, null, persistItem("Item " + seeded + "c"));
            seeded++;
        }
        return catalogStatementsAfter(0);
    }
}
