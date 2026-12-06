package org.wolvitor.Classes.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellList;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// PickedPartGuards on homebrew class and subclass trees: the species guards
// (SpeciesServiceTest), plus nested choices and a FEAT choice's attached feats.
@DataJpaTest
@Import({ClassManagementService.class, SubclassService.class, SubclassCatalog.class, FeatureTreeOperations.class,
        ActionPassiveRules.class, ClassCopier.class, org.wolvitor.CharacterSheet.services.ImportAdjustmentService.class,
        org.wolvitor.CharacterSheet.derived.SheetCalculator.class, PickedPartGuards.class, FeatPickRules.class,
        org.wolvitor.Spells.services.ClassSpellLists.class})
class ClassPickedPartGuardsTest {

    @Autowired private TestEntityManager entityManager;
    @Autowired private ClassManagementService classes;
    @Autowired private SubclassService subclasses;

    private User dm;
    private Campaign campaign;
    private CharacterClass cls;
    private Subclass subclass;

    @BeforeEach
    void seed() {
        dm = entityManager.persist(new User(null, "DM", "dm@class-guards.invalid", null, null, true, null, null));
        campaign = entityManager.persist(new Campaign("Class Guards Campaign", "code-cg-1",
                new ArrayList<>(List.of(dm)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Class Guards Campaign", false)));
        cls = entityManager.persist(new CharacterClass(null, campaign.getId(), "Warden", new ArrayList<>()));
        subclass = entityManager.persist(new Subclass(null, cls, campaign.getId(), "Oath of Moss"));
        entityManager.flush();
    }

    // One tree per root, so each test runs against a class and a subclass.
    private interface Tree {
        ResponseEntity<?> add(FeatureRequestDTO request);
        ResponseEntity<?> edit(Long featureId, FeatureRequestDTO request);
        ResponseEntity<?> remove(Long featureId);
        ResponseEntity<?> addOption(Long choiceId, OptionRequestDTO request);
    }

    private Tree classTree() {
        return new Tree() {
            public ResponseEntity<?> add(FeatureRequestDTO r) { return classes.addFeature(campaign.getId(), dm.getId(), cls.getId(), r); }
            public ResponseEntity<?> edit(Long id, FeatureRequestDTO r) { return classes.editFeature(campaign.getId(), dm.getId(), cls.getId(), id, r); }
            public ResponseEntity<?> remove(Long id) { return classes.removeFeature(campaign.getId(), dm.getId(), cls.getId(), id); }
            public ResponseEntity<?> addOption(Long id, OptionRequestDTO r) { return classes.addOption(campaign.getId(), dm.getId(), cls.getId(), id, r); }
        };
    }

    private Tree subclassTree() {
        return new Tree() {
            public ResponseEntity<?> add(FeatureRequestDTO r) { return subclasses.addFeature(campaign.getId(), dm.getId(), subclass.getId(), r); }
            public ResponseEntity<?> edit(Long id, FeatureRequestDTO r) { return subclasses.editFeature(campaign.getId(), dm.getId(), subclass.getId(), id, r); }
            public ResponseEntity<?> remove(Long id) { return subclasses.removeFeature(campaign.getId(), dm.getId(), subclass.getId(), id); }
            public ResponseEntity<?> addOption(Long id, OptionRequestDTO r) { return subclasses.addOption(campaign.getId(), dm.getId(), subclass.getId(), id, r); }
        };
    }

    private static String message(ResponseEntity<?> response) {
        return ((Map<?, ?>) response.getBody()).get("message").toString();
    }

    static FeatureRequestDTO choice(String name, SelectionType type, int level, PickCountRowDTO... rows) {
        FeatureRequestDTO request = new FeatureRequestDTO();
        request.setKind(FeatureKind.CHOICE);
        request.setName(name);
        request.setLevel(level);
        request.setDescription("d");
        request.setSelectionType(type);
        request.setPickCounts(List.of(rows));
        return request;
    }

    static FeatureRequestDTO languages(String name, int picks, String... allowed) {
        FeatureRequestDTO request = choice(name, SelectionType.PROFICIENCY, 1, new PickCountRowDTO(1, picks));
        request.setProficiencyCategory(ProficiencyCategory.LANGUAGE);
        request.setAllowedValues(List.of(allowed));
        return request;
    }

    private Long added(Tree tree, FeatureRequestDTO request) {
        assertThat(tree.add(request).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return byName(request.getName()).getId();
    }

    private Feature byName(String name) {
        entityManager.flush();
        return entityManager.getEntityManager()
                .createQuery("SELECT f FROM Feature f WHERE f.name = :name", Feature.class)
                .setParameter("name", name).getSingleResult();
    }

    // A character with one class entry at `level`, on the class and the subclass.
    private Character character(int level) {
        Character character = new Character();
        character.setCampaignId(campaign.getId());
        character.setOwnerId(dm.getId());
        character.setName("PC");
        entityManager.persist(character);
        Class entry = new Class();
        entry.setCharacter(character);
        entry.setName(cls.getName());
        entry.setLevel(level);
        entry.setFirstClass(true);
        entry.setLinkedClass(cls);
        entry.setLinkedSubclass(subclass);
        entityManager.persist(entry);
        character.getClasses().add(entry);
        return character;
    }

    private long pickCount() {
        return entityManager.getEntityManager().createQuery("SELECT count(p) FROM CharacterPick p", Long.class)
                .getSingleResult();
    }

    private void pickedPartsAreGuarded(Tree tree, String name) {
        Long languageId = added(tree, languages(name, 2, "ELVISH", "DWARVISH", "GIANT"));
        Feature languageChoice = entityManager.find(Feature.class, languageId);
        Character character = character(5);
        character.getPicks().add(CharacterPick.value(character, languageChoice, "ELVISH"));
        character.getPicks().add(CharacterPick.value(character, languageChoice, "DWARVISH"));
        entityManager.flush();

        ResponseEntity<?> removed = tree.remove(languageId);
        assertThat(removed.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(removed)).isEqualTo("a character has picked '" + name + "' or something inside it; it can't be deleted");

        ResponseEntity<?> narrowed = tree.edit(languageId, languages(name, 2, "DWARVISH", "GIANT"));
        assertThat(narrowed.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(narrowed)).isEqualTo("a character picked 'ELVISH' for '" + name + "'; keep it in the allowed list");

        ResponseEntity<?> fewer = tree.edit(languageId, languages(name, 1, "ELVISH", "DWARVISH"));
        assertThat(fewer.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(fewer)).isEqualTo("a character made 2 picks for '" + name + "'; it can't allow fewer");

        FeatureRequestDTO tools = languages(name, 2);
        tools.setProficiencyCategory(ProficiencyCategory.TOOL);
        assertThat(tree.edit(languageId, tools).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        assertThat(tree.edit(languageId, languages(name, 2, "ELVISH", "DWARVISH")).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(tree.edit(languageId, languages(name, 2)).getStatusCode()).isEqualTo(HttpStatus.OK);
        entityManager.flush();
        assertThat(pickCount()).isEqualTo(2);
    }

    @Test
    void pickedClassPartsAreGuarded() {
        pickedPartsAreGuarded(classTree(), "Class Tongues");
    }

    @Test
    void pickedSubclassPartsAreGuarded() {
        pickedPartsAreGuarded(subclassTree(), "Subclass Tongues");
    }

    private void pickedOptionsAndSkillsAreGuarded(Tree tree, String prefix) {
        Long choiceId = added(tree, choice(prefix + " Style", SelectionType.OPTIONS, 1, new PickCountRowDTO(1, 1)));
        OptionRequestDTO option = new OptionRequestDTO();
        option.setName(prefix + " Kept");
        option.setDescription("d");
        tree.addOption(choiceId, option);
        option.setName(prefix + " Free");
        tree.addOption(choiceId, option);
        Feature optionChoice = entityManager.find(Feature.class, choiceId);
        Feature kept = byName(prefix + " Kept");
        Feature free = byName(prefix + " Free");

        SkillDefinition insight = entityManager.persist(new SkillDefinition());
        SkillDefinition religion = entityManager.persist(new SkillDefinition());
        FeatureRequestDTO skills = choice(prefix + " Skills", SelectionType.PROFICIENCY, 1, new PickCountRowDTO(1, 1));
        skills.setProficiencyCategory(ProficiencyCategory.SKILL);
        skills.setAllowedSkillIds(List.of(insight.getId(), religion.getId()));
        Long skillChoiceId = added(tree, skills);
        Character character = character(3);
        character.getPicks().add(CharacterPick.option(character, optionChoice, kept));
        character.getPicks().add(CharacterPick.skill(character, entityManager.find(Feature.class, skillChoiceId), insight));
        entityManager.flush();

        assertThat(tree.remove(kept.getId()).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(tree.remove(choiceId).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(tree.remove(free.getId()).getStatusCode()).isEqualTo(HttpStatus.OK);

        FeatureRequestDTO narrowed = choice(prefix + " Skills", SelectionType.PROFICIENCY, 1, new PickCountRowDTO(1, 1));
        narrowed.setProficiencyCategory(ProficiencyCategory.SKILL);
        narrowed.setAllowedSkillIds(List.of(religion.getId()));
        assertThat(tree.edit(skillChoiceId, narrowed).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        entityManager.flush();
        assertThat(pickCount()).isEqualTo(2);
    }

    @Test
    void pickedClassOptionsAndSkillsAreGuarded() {
        pickedOptionsAndSkillsAreGuarded(classTree(), "Class");
    }

    @Test
    void pickedSubclassOptionsAndSkillsAreGuarded() {
        pickedOptionsAndSkillsAreGuarded(subclassTree(), "Subclass");
    }

    // A choice nested under an option (seeded trees have them; FeatureTreeOperations
    // builds them for any root): the option and the outer choice are guarded too.
    private void nestedPicksAreGuarded(Tree tree, String prefix) {
        Long outerId = added(tree, choice(prefix + " Outer", SelectionType.OPTIONS, 1, new PickCountRowDTO(1, 1)));
        OptionRequestDTO option = new OptionRequestDTO();
        option.setName(prefix + " Holder");
        option.setDescription("d");
        tree.addOption(outerId, option);
        Feature holder = byName(prefix + " Holder");
        Feature nested = new Feature();
        nested.setName(prefix + " Nested");
        nested.setDescription("d");
        nested.setLevel(1);
        nested.setKind(FeatureKind.CHOICE);
        nested.setSelectionType(SelectionType.PROFICIENCY);
        nested.setProficiencyCategory(ProficiencyCategory.LANGUAGE);
        nested.setParentFeature(holder);
        holder.getOptions().add(nested);
        entityManager.persist(nested);
        // Only the nested choice is picked, two levels below the outer choice.
        Character character = character(1);
        character.getPicks().add(CharacterPick.value(character, nested, "ELVISH"));
        entityManager.flush();

        assertThat(tree.remove(holder.getId()).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(tree.remove(outerId).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(pickCount()).isEqualTo(1);
    }

    @Test
    void nestedClassPicksAreGuarded() {
        nestedPicksAreGuarded(classTree(), "Class");
    }

    @Test
    void nestedSubclassPicksAreGuarded() {
        nestedPicksAreGuarded(subclassTree(), "Subclass");
    }

    // Removing a FEAT choice would set the attached feats' choice_feature_id to
    // null (V39 ON DELETE SET NULL): the feat would silently lose its link.
    private Long featChoice(Tree tree, String name) {
        Long id = added(tree, choice(name, SelectionType.FEAT, 4, new PickCountRowDTO(4, 1)));
        Feat feat = entityManager.persist(new Feat(null, campaign.getId(), name + " Feat"));
        Character character = character(4);
        CharacterFeat row = new CharacterFeat(null, character, feat.getName(), feat, 0);
        row.setChoiceFeature(entityManager.find(Feature.class, id));
        entityManager.persist(row);
        entityManager.flush();
        return id;
    }

    @Test
    void anAttachedFeatGuardsItsClassChoice() {
        Long id = featChoice(classTree(), "Class Feat Choice");

        ResponseEntity<?> removed = classTree().remove(id);

        assertThat(removed.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(removed)).isEqualTo(
                "a character took a feat for 'Class Feat Choice' or a choice inside it; it can't be deleted");
    }

    // An attached feat is the FEAT choice's pick: it counts for the level guards too.
    @Test
    void anAttachedFeatCountsAsAPick() {
        Long id = featChoice(classTree(), "Class Late Feat");

        ResponseEntity<?> raised = classTree().edit(id, choice("Class Late Feat", SelectionType.FEAT, 5,
                new PickCountRowDTO(5, 1)));
        assertThat(raised.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(raised)).isEqualTo("a level 4 character picked 'Class Late Feat'; it can't move above level 4");
    }

    @Test
    void anAttachedFeatGuardsItsSubclassChoice() {
        Long id = featChoice(subclassTree(), "Subclass Feat Choice");

        assertThat(subclassTree().remove(id).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    // --- abilities, spells and level (FeatService.narrowingProblem's branches) ---

    private static FeatureRequestDTO abilities(String name, boolean repeat, int picks, Ability... allowed) {
        FeatureRequestDTO request = choice(name, SelectionType.ABILITY, 1, new PickCountRowDTO(1, picks));
        request.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        request.setAllowRepeat(repeat);
        request.setAbilities(List.of(allowed));
        return request;
    }

    private void abilityPicksAreGuarded(Tree tree, String name) {
        Long id = added(tree, abilities(name, true, 2, Ability.STR, Ability.CON));
        Feature selection = entityManager.find(Feature.class, id);
        Character character = character(1);
        character.getPicks().add(CharacterPick.ability(character, selection, Ability.STR));
        character.getPicks().add(CharacterPick.ability(character, selection, Ability.STR));
        entityManager.flush();

        ResponseEntity<?> narrowed = tree.edit(id, abilities(name, true, 2, Ability.CON, Ability.DEX));
        assertThat(narrowed.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(narrowed)).isEqualTo("a character picked STR for '" + name + "'; keep it in the allowed abilities");

        ResponseEntity<?> noRepeat = tree.edit(id, abilities(name, false, 2, Ability.STR, Ability.CON));
        assertThat(noRepeat.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(noRepeat)).isEqualTo("a character picked STR twice for '" + name + "'; allowRepeat must stay on");

        assertThat(tree.edit(id, abilities(name, true, 2, Ability.STR, Ability.WIS)).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void classAbilityPicksAreGuarded() {
        abilityPicksAreGuarded(classTree(), "Class Boost");
    }

    @Test
    void subclassAbilityPicksAreGuarded() {
        abilityPicksAreGuarded(subclassTree(), "Subclass Boost");
    }

    private static FeatureRequestDTO spells(String name, int spellLevel) {
        FeatureRequestDTO request = choice(name, SelectionType.SPELLS, 1, new PickCountRowDTO(1, 1));
        request.setSpellLevel(spellLevel);
        return request;
    }

    private void spellPicksAreGuarded(Tree tree, String name) {
        CharacterClass wizard = entityManager.persist(new CharacterClass(null, null, name + " Wizard", new ArrayList<>()));
        CharacterClass bard = entityManager.persist(new CharacterClass(null, null, name + " Bard", new ArrayList<>()));
        Spell fireBolt = new Spell();
        fireBolt.setName(name + " Fire Bolt");
        fireBolt.setLevel(0);
        fireBolt.setAttackRoll(true);
        entityManager.persist(fireBolt);
        entityManager.persist(new SpellList(null, campaign.getId(), name + " Wizard list",
                new ArrayList<>(List.of(wizard)), new ArrayList<>(List.of(fireBolt))));
        Long id = added(tree, spells(name, 0));
        Character character = character(1);
        character.getPicks().add(CharacterPick.spell(character, entityManager.find(Feature.class, id), fireBolt));
        entityManager.flush();
        String excluded = "a character picked '" + name + " Fire Bolt' for '" + name
                + "'; the new spell filter would exclude it";

        ResponseEntity<?> level = tree.edit(id, spells(name, 1));
        assertThat(level.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(level)).isEqualTo(excluded);

        FeatureRequestDTO bardOnly = spells(name, 0);
        bardOnly.setSpellClassId(bard.getId());
        assertThat(message(tree.edit(id, bardOnly))).isEqualTo(excluded);

        FeatureRequestDTO ritualOnly = spells(name, 0);
        ritualOnly.setRitualOnly(true);
        assertThat(message(tree.edit(id, ritualOnly))).isEqualTo(excluded);

        // Kept: the wizard's list holds it, and it needs an attack roll.
        FeatureRequestDTO kept = spells(name, 0);
        kept.setSpellClassId(wizard.getId());
        kept.setAttackRollOnly(true);
        assertThat(tree.edit(id, kept).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void classSpellPicksAreGuarded() {
        spellPicksAreGuarded(classTree(), "Class Cantrip");
    }

    @Test
    void subclassSpellPicksAreGuarded() {
        spellPicksAreGuarded(subclassTree(), "Subclass Cantrip");
    }

    // The pick-count row in effect at the character's class level counts,
    // not the largest row; and the choice can't move above that level.
    private void levelIsGuarded(Tree tree, String name) {
        Long id = added(tree, languages(name, 2, "ELVISH", "DWARVISH", "GIANT"));
        Feature selection = entityManager.find(Feature.class, id);
        Character character = character(3);
        character.getPicks().add(CharacterPick.value(character, selection, "ELVISH"));
        character.getPicks().add(CharacterPick.value(character, selection, "DWARVISH"));
        entityManager.flush();

        FeatureRequestDTO later = languages(name, 2, "ELVISH", "DWARVISH", "GIANT");
        later.setPickCounts(List.of(new PickCountRowDTO(1, 1), new PickCountRowDTO(5, 2)));
        ResponseEntity<?> fewer = tree.edit(id, later);
        assertThat(fewer.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(fewer)).isEqualTo("a character made 2 picks for '" + name + "'; it can't allow fewer");

        FeatureRequestDTO raised = languages(name, 2, "ELVISH", "DWARVISH", "GIANT");
        raised.setLevel(4);
        raised.setPickCounts(List.of(new PickCountRowDTO(4, 2)));
        ResponseEntity<?> above = tree.edit(id, raised);
        assertThat(above.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(above)).isEqualTo(
                "a level 3 character picked '" + name + "'; it can't move above level 3");

        // At the character's level it is fine, and so is a later row on top.
        FeatureRequestDTO same = languages(name, 2, "ELVISH", "DWARVISH", "GIANT");
        same.setLevel(3);
        same.setPickCounts(List.of(new PickCountRowDTO(3, 2), new PickCountRowDTO(5, 3)));
        assertThat(tree.edit(id, same).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void classLevelIsGuarded() {
        levelIsGuarded(classTree(), "Class Late Tongues");
    }

    @Test
    void subclassLevelIsGuarded() {
        levelIsGuarded(subclassTree(), "Subclass Late Tongues");
    }

    // --- review round 2: ordering and edge cases ---

    // A spellClassId the tree can't resolve is the tree's 400, never a 409.
    @Test
    void aForeignSpellClassIsTheTreesBadRequest() {
        Spell light = new Spell();
        light.setName("Light");
        light.setLevel(0);
        entityManager.persist(light);
        Long id = added(classTree(), spells("Foreign Cantrip", 0));
        Character character = character(1);
        character.getPicks().add(CharacterPick.spell(character, entityManager.find(Feature.class, id), light));
        CharacterClass foreign = entityManager.persist(new CharacterClass(null, campaign.getId() + 1000,
                "Foreign Wizard", new ArrayList<>()));
        entityManager.flush();
        FeatureRequestDTO request = spells("Foreign Cantrip", 0);
        request.setSpellClassId(foreign.getId());

        ResponseEntity<?> response = classTree().edit(id, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(message(response)).isEqualTo("spellClassId must be a global class or a class of this campaign");
    }

    // A nested choice is reached through its option, never by its own level,
    // so its level is not compared with the character's. The pick-count rows
    // still are (the first row sits at the choice's level), so a raise above
    // the character's level is refused as "fewer picks".
    @Test
    void aNestedChoiceHasNoLevelGuardOfItsOwn() {
        Long outerId = added(classTree(), choice("Deep Outer", SelectionType.OPTIONS, 1, new PickCountRowDTO(1, 1)));
        OptionRequestDTO option = new OptionRequestDTO();
        option.setName("Deep Holder");
        option.setDescription("d");
        classTree().addOption(outerId, option);
        Feature holder = byName("Deep Holder");
        Feature nested = new Feature();
        nested.setName("Deep Tongue");
        nested.setDescription("d");
        nested.setLevel(1);
        nested.setKind(FeatureKind.CHOICE);
        nested.setSelectionType(SelectionType.PROFICIENCY);
        nested.setProficiencyCategory(ProficiencyCategory.LANGUAGE);
        nested.setParentFeature(holder);
        holder.getOptions().add(nested);
        entityManager.persist(nested);
        Character character = character(2);
        character.getPicks().add(CharacterPick.value(character, nested, "ELVISH"));
        entityManager.flush();

        FeatureRequestDTO raised = languages("Deep Tongue", 1);
        raised.setLevel(3);
        raised.setPickCounts(List.of(new PickCountRowDTO(3, 1)));
        ResponseEntity<?> response = classTree().edit(nested.getId(), raised);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(response)).isEqualTo("a character made 1 picks for 'Deep Tongue'; it can't allow fewer");
    }

    // The basis is the entry of this class, not another entry or the total.
    @Test
    void anotherClassEntrysLevelDoesNotCount() {
        Long id = added(classTree(), languages("Two Class Tongues", 2, "ELVISH", "DWARVISH"));
        Feature selection = entityManager.find(Feature.class, id);
        Character character = character(2);
        CharacterClass other = entityManager.persist(new CharacterClass(null, campaign.getId(), "Other", new ArrayList<>()));
        Class second = new Class();
        second.setCharacter(character);
        second.setName("Other");
        second.setLevel(7);
        second.setLinkedClass(other);
        entityManager.persist(second);
        character.getClasses().add(second);
        character.getPicks().add(CharacterPick.value(character, selection, "ELVISH"));
        character.getPicks().add(CharacterPick.value(character, selection, "DWARVISH"));
        entityManager.flush();

        FeatureRequestDTO later = languages("Two Class Tongues", 2, "ELVISH", "DWARVISH");
        later.setPickCounts(List.of(new PickCountRowDTO(1, 1), new PickCountRowDTO(5, 2)));
        assertThat(message(classTree().edit(id, later)))
                .isEqualTo("a character made 2 picks for 'Two Class Tongues'; it can't allow fewer");

        FeatureRequestDTO raised = languages("Two Class Tongues", 2, "ELVISH", "DWARVISH");
        raised.setLevel(3);
        raised.setPickCounts(List.of(new PickCountRowDTO(3, 2)));
        assertThat(message(classTree().edit(id, raised)))
                .isEqualTo("a level 2 character picked 'Two Class Tongues'; it can't move above level 2");
    }

    // A pick whose class entry was unlinked has no level basis: the largest
    // row counts and the level is not checked.
    @Test
    void aPickWithoutItsEntryHasNoLevelBasis() {
        Long id = added(classTree(), languages("Orphan Tongues", 2, "ELVISH", "DWARVISH"));
        Feature selection = entityManager.find(Feature.class, id);
        Character character = character(2);
        character.getClasses().get(0).setLinkedClass(null);
        character.getClasses().get(0).setLinkedSubclass(null);
        character.getPicks().add(CharacterPick.value(character, selection, "ELVISH"));
        character.getPicks().add(CharacterPick.value(character, selection, "DWARVISH"));
        entityManager.flush();

        FeatureRequestDTO raised = languages("Orphan Tongues", 2, "ELVISH", "DWARVISH");
        raised.setLevel(10);
        raised.setPickCounts(List.of(new PickCountRowDTO(10, 2)));
        assertThat(classTree().edit(id, raised).getStatusCode()).isEqualTo(HttpStatus.OK);

        FeatureRequestDTO fewer = languages("Orphan Tongues", 1, "ELVISH", "DWARVISH");
        fewer.setLevel(10);
        fewer.setPickCounts(List.of(new PickCountRowDTO(10, 1)));
        assertThat(message(classTree().edit(id, fewer)))
                .isEqualTo("a character made 2 picks for 'Orphan Tongues'; it can't allow fewer");
    }

    @Test
    void attachedFeatsCountForFewerPicks() {
        Long id = added(classTree(), choice("Two Feats", SelectionType.FEAT, 4, new PickCountRowDTO(4, 2)));
        Character character = character(4);
        for (int position = 0; position < 2; position++) {
            Feat feat = entityManager.persist(new Feat(null, campaign.getId(), "Two Feats " + position));
            CharacterFeat row = new CharacterFeat(null, character, feat.getName(), feat, position);
            row.setChoiceFeature(entityManager.find(Feature.class, id));
            entityManager.persist(row);
        }
        entityManager.flush();

        ResponseEntity<?> fewer = classTree().edit(id, choice("Two Feats", SelectionType.FEAT, 4, new PickCountRowDTO(4, 1)));

        assertThat(fewer.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(fewer)).isEqualTo("a character made 2 picks for 'Two Feats'; it can't allow fewer");
    }

    @Test
    void attackRollOnlyAloneExcludesAPick() {
        Spell guidance = new Spell();
        guidance.setName("Guidance");
        guidance.setLevel(0);
        entityManager.persist(guidance);
        Long id = added(classTree(), spells("Attack Cantrip", 0));
        Character character = character(1);
        character.getPicks().add(CharacterPick.spell(character, entityManager.find(Feature.class, id), guidance));
        entityManager.flush();
        FeatureRequestDTO attackOnly = spells("Attack Cantrip", 0);
        attackOnly.setAttackRollOnly(true);

        ResponseEntity<?> response = classTree().edit(id, attackOnly);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(message(response)).isEqualTo(
                "a character picked 'Guidance' for 'Attack Cantrip'; the new spell filter would exclude it");
    }

    @Test
    void unpickedPartsCanStillGoOrNarrow() {
        Map<String, Tree> trees = Map.of("Free Class", classTree(), "Free Subclass", subclassTree());
        for (Map.Entry<String, Tree> entry : trees.entrySet()) {
            String name = entry.getKey();
            Tree tree = entry.getValue();
            Long id = added(tree, languages(name, 2, "ELVISH", "DWARVISH"));
            assertThat(tree.edit(id, languages(name, 1, "GIANT")).getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(tree.remove(id).getStatusCode()).isEqualTo(HttpStatus.OK);
        }
    }
}
