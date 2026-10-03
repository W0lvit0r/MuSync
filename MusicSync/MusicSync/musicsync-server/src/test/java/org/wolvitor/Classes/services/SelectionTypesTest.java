package org.wolvitor.Classes.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeatureRoot;
import org.wolvitor.Classes.entities.FeatureSelectionValue;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.ConditionEffectRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.ModificationEffectRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.Classes.repos.SpellEffectRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SpellChoiceAccess;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

// Seeding spec D4 (model-extensions Task 7): PROFICIENCY and FEAT join
// OPTIONS/ABILITY/SPELLS as Selection types allowed on every FeatureRoot
// (class, subclass, species, feat) -- the "Ability and Spells Selections
// exist on feats only" gate in FeatureTreeOperations.selectionProblem is
// gone. A feat's own single-pickCounts-row rule (D8) and the ability/spell
// field narrowing stay; PROFICIENCY gets the analogous proficiencyCategory
// narrowing, and FEAT takes no fields of its own.
@ExtendWith(MockitoExtension.class)
class SelectionTypesTest {

    @Mock
    private FeatureRepository featureRepository;
    @Mock
    private ActionRepository actionRepository;
    @Mock
    private PassiveRepository passiveRepository;
    @Mock
    private ModificationEffectRepository modificationEffectRepository;
    @Mock
    private ConditionEffectRepository conditionEffectRepository;
    @Mock
    private SpellEffectRepository spellEffectRepository;
    @Mock
    private org.wolvitor.Classes.repos.ProficiencyEffectRepository proficiencyEffectRepository;
    @Mock
    private SkillDefinitionRepository skillDefinitionRepository;
    @Mock
    private SpellRepository spellRepository;
    @Mock
    private SubclassCatalog catalog;
    @Mock
    private CharacterClassRepository characterClassRepository;

    private long nextId;
    private FeatureTreeOperations ops;

    @BeforeEach
    void setUp() {
        nextId = 100L;
        ActionPassiveRules rules = new ActionPassiveRules(actionRepository, modificationEffectRepository,
                conditionEffectRepository, spellEffectRepository, skillDefinitionRepository, spellRepository, proficiencyEffectRepository);
        ops = new FeatureTreeOperations(featureRepository, actionRepository, passiveRepository, rules, catalog, skillDefinitionRepository,
                characterClassRepository);
    }

    private void stubFeatureSave() {
        when(featureRepository.save(any())).thenAnswer(inv -> {
            Feature f = inv.getArgument(0);
            if (f.getId() == null) {
                f.setId(nextId++);
            }
            return f;
        });
    }

    private static FeatureRequestDTO request(int level, List<PickCountRowDTO> pickCounts) {
        FeatureRequestDTO r = new FeatureRequestDTO(level, "desc", null, null);
        r.setName("Selection");
        r.setKind(FeatureKind.CHOICE);
        r.setPickCounts(pickCounts);
        return r;
    }

    private static PickCountRowDTO row(int level, int picks) {
        return new PickCountRowDTO(level, picks);
    }

    private static CharacterClass homebrewClass() {
        return new CharacterClass(10L, 1L, "Fighter (Homebrew)", new ArrayList<>());
    }

    private static Species homebrewSpecies() {
        return new Species(20L, 1L, null, "Goblin (Homebrew)");
    }

    private static Feat homebrewFeat() {
        return new Feat(30L, 1L, "Skilled (Homebrew)");
    }

    private static void assertBadRequest(ResponseEntity<?> response, String message) {
        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        @SuppressWarnings("unchecked")
        Map<String, String> body = (Map<String, String>) response.getBody();
        assertThat(body.get("message")).isEqualTo(message);
    }

    // --- every type on every root ---

    @Test
    void abilitySelectionNowAllowedOnClassRoot() {
        // Two allowed abilities, so the level-5 row's 2 picks stay valid
        // under M2's per-row cap check (every row is checked now, not just
        // rows.get(0)).
        FeatureRequestDTO request = request(1, List.of(row(1, 1), row(5, 2)));
        request.setSelectionType(SelectionType.ABILITY);
        request.setAbilities(List.of(Ability.CON, Ability.STR));
        request.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);

        assertThat(ops.selectionProblem(homebrewClass(), request)).isNull();
    }

    @Test
    void spellsSelectionAllowedOnSpeciesRoot() {
        FeatureRequestDTO request = request(1, List.of(row(1, 1), row(5, 2)));
        request.setSelectionType(SelectionType.SPELLS);
        request.setSpellLevel(0);

        assertThat(ops.selectionProblem(homebrewSpecies(), request)).isNull();
    }

    @Test
    void featStillRequiresSingleRowPickCounts() { // D8 stays even though the feats-only gate is gone
        FeatureRequestDTO request = request(1, List.of(row(1, 1), row(5, 2)));

        assertBadRequest(ops.selectionProblem(homebrewFeat(), request),
                "a feat's Selection has exactly one pickCounts row, at level 1");
    }

    // --- M2: ABILITY pick caps apply to EVERY pickCounts row ---

    @Test
    void aLaterRowExceedingTheAllowedCountIsRejected() {
        // rows.get(0) (level 1, 1 pick) is within the single allowed
        // ability, but the level-5 row raises picks to 2 -- exceeding it.
        // The old code only checked rows.get(0) and would have let this
        // through.
        FeatureRequestDTO request = request(1, List.of(row(1, 1), row(5, 2)));
        request.setSelectionType(SelectionType.ABILITY);
        request.setAbilities(List.of(Ability.CON));
        request.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);

        assertBadRequest(ops.selectionProblem(homebrewClass(), request),
                "picks can't exceed the number of allowed abilities unless allowRepeat is on");
    }

    @Test
    void aLaterRowExceedingTwiceTheAllowedCountIsRejectedEvenWithAllowRepeat() {
        // Ruling F1: allowRepeat still caps picks at 2x the allowed set.
        // rows.get(0) (level 1, 2 picks) is within 2x the single allowed
        // ability, but the level-5 row raises picks to 3 -- exceeding it.
        FeatureRequestDTO request = request(1, List.of(row(1, 2), row(5, 3)));
        request.setSelectionType(SelectionType.ABILITY);
        request.setAbilities(List.of(Ability.CON));
        request.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        request.setAllowRepeat(true);

        assertBadRequest(ops.selectionProblem(homebrewClass(), request),
                "picks can't exceed twice the number of allowed abilities, even with allowRepeat on");
    }

    // --- B3a: spellClassId on every root ---

    private static FeatureRequestDTO spells(int level, List<PickCountRowDTO> rows) {
        FeatureRequestDTO r = request(level, rows);
        r.setSelectionType(SelectionType.SPELLS);
        r.setSpellLevel(0);
        return r;
    }

    private static CharacterClass globalClass(long id) {
        return new CharacterClass(id, null, "Warlock", new ArrayList<>());
    }

    @Test
    void spellClassOnAClassFeature() {
        FeatureRequestDTO request = spells(1, List.of(row(1, 1), row(5, 2)));
        request.setSpellClassId(5L);

        assertThat(ops.selectionProblem(homebrewClass(), request)).isNull();
    }

    @Test
    void spellClassOnASpeciesAndSubclassFeature() {
        FeatureRequestDTO request = spells(1, List.of(row(1, 1), row(5, 2)));
        request.setSpellClassId(5L);

        assertThat(ops.selectionProblem(homebrewSpecies(), request)).isNull();
        assertThat(ops.selectionProblem(new Subclass(40L, homebrewClass(), 1L, "Champion (Homebrew)"), request))
                .isNull();
    }

    @Test
    void everyRootStoresAGlobalSpellClass() {
        stubFeatureSave();
        CharacterClass warlock = globalClass(5L);
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(warlock));
        FeatureRequestDTO request = spells(1, List.of(row(1, 1)));
        request.setSpellClassId(5L);

        for (FeatureRoot root : List.of(homebrewClass(), new Subclass(40L, homebrewClass(), 1L, "Champion (Homebrew)"),
                homebrewSpecies(), homebrewFeat())) {
            assertThat(ops.addFeature(root, request)).isNull();
            assertThat(root.getFeatures().get(0).getSpellClass()).isSameAs(warlock);
        }
    }

    @Test
    void spellClassOfAnotherCampaign() {
        CharacterClass elsewhere = new CharacterClass(6L, 2L, "Warlock (Elsewhere)", new ArrayList<>());
        when(characterClassRepository.findById(6L)).thenReturn(Optional.of(elsewhere));
        FeatureRequestDTO request = spells(1, List.of(row(1, 1), row(5, 2)));
        request.setSpellClassId(6L);

        for (FeatureRoot root : List.of(homebrewClass(), homebrewSpecies())) {
            assertBadRequest(ops.addFeature(root, request),
                    "spellClassId must be a global class or a class of this campaign");
        }
        assertBadRequest(ops.withSpellClass(homebrewClass(), request, c -> null),
                "spellClassId must be a global class or a class of this campaign");
    }

    @Test
    void spellClassOfTheRootsOwnCampaignIsFine() {
        stubFeatureSave();
        CharacterClass own = new CharacterClass(6L, 1L, "Warlock (Own)", new ArrayList<>());
        when(characterClassRepository.findById(6L)).thenReturn(Optional.of(own));
        FeatureRequestDTO request = spells(1, List.of(row(1, 1)));
        request.setSpellClassId(6L);
        CharacterClass root = homebrewClass();

        assertThat(ops.addFeature(root, request)).isNull();

        assertThat(root.getFeatures().get(0).getSpellClass()).isSameAs(own);
    }

    @Test
    void anUnknownSpellClassIsRejected() {
        when(characterClassRepository.findById(7L)).thenReturn(Optional.empty());
        FeatureRequestDTO request = spells(1, List.of(row(1, 1)));
        request.setSpellClassId(7L);

        assertBadRequest(ops.addFeature(homebrewClass(), request),
                "spellClassId must be a global class or a class of this campaign");
    }

    // --- B3a: ritual / attack-roll filters and availability ---

    private static final String SPELL_SETTINGS_MESSAGE =
            "ritualOnly, attackRollOnly, spellAccess, spellUses and spellRegainAt belong to a Spells Selection";

    private static FeatureRequestDTO limited(int uses, RegainAt regain) {
        FeatureRequestDTO r = spells(6, List.of(row(6, 1)));
        r.setSpellAccess(SpellChoiceAccess.LIMITED);
        r.setSpellUses(uses);
        r.setSpellRegainAt(regain);
        return r;
    }

    @Test
    void spellSettingsNeedSpells() {
        List<java.util.function.Consumer<FeatureRequestDTO>> settings = List.of(
                r -> r.setRitualOnly(true),
                r -> r.setAttackRollOnly(true),
                r -> r.setSpellAccess(SpellChoiceAccess.AT_WILL),
                r -> r.setSpellUses(1),
                r -> r.setSpellRegainAt(RegainAt.LONG_REST));
        for (java.util.function.Consumer<FeatureRequestDTO> setting : settings) {
            FeatureRequestDTO request = request(1, List.of(row(1, 1)));
            setting.accept(request);

            assertBadRequest(ops.selectionProblem(homebrewClass(), request), SPELL_SETTINGS_MESSAGE);
        }
    }

    @Test
    void falseFiltersAreNotSettings() {
        FeatureRequestDTO request = request(1, List.of(row(1, 1)));
        request.setRitualOnly(false);
        request.setAttackRollOnly(false);

        assertThat(ops.selectionProblem(homebrewClass(), request)).isNull();
    }

    @Test
    void limitedNeedsUsesAndRest() {
        String message = "a limited Spells Selection needs spellUses of at least 1 and a spellRegainAt";

        assertBadRequest(ops.selectionProblem(homebrewClass(), limited(1, null)), message);
        assertBadRequest(ops.selectionProblem(homebrewClass(), limited(0, RegainAt.LONG_REST)), message);
        FeatureRequestDTO noUses = limited(1, RegainAt.LONG_REST);
        noUses.setSpellUses(null);
        assertBadRequest(ops.selectionProblem(homebrewClass(), noUses), message);
    }

    @Test
    void regainIsShortOrLong() {
        assertBadRequest(ops.selectionProblem(homebrewClass(), limited(1, RegainAt.DAWN)),
                "spellRegainAt must be SHORT_REST or LONG_REST");
    }

    @Test
    void usesOnlyWithLimited() {
        String message = "spellUses and spellRegainAt are only allowed with spellAccess LIMITED";
        FeatureRequestDTO atWill = spells(1, List.of(row(1, 1)));
        atWill.setSpellAccess(SpellChoiceAccess.AT_WILL);
        atWill.setSpellUses(1);
        assertBadRequest(ops.selectionProblem(homebrewClass(), atWill), message);

        FeatureRequestDTO noAccess = spells(1, List.of(row(1, 1)));
        noAccess.setSpellRegainAt(RegainAt.SHORT_REST);
        assertBadRequest(ops.selectionProblem(homebrewClass(), noAccess), message);
    }

    @Test
    void validLimitedChoice() {
        FeatureRequestDTO request = limited(1, RegainAt.LONG_REST);
        request.setSpellClassId(5L);

        for (FeatureRoot root : List.of(homebrewClass(), homebrewSpecies(), homebrewFeat())) {
            assertThat(ops.selectionProblem(root, request)).isNull();
        }
    }

    @Test
    void validAtWillAndFilteredChoices() {
        FeatureRequestDTO atWill = spells(1, List.of(row(1, 1)));
        atWill.setSpellAccess(SpellChoiceAccess.AT_WILL);
        atWill.setRitualOnly(true);
        atWill.setAttackRollOnly(true);

        assertThat(ops.selectionProblem(homebrewClass(), atWill)).isNull();
    }

    @Test
    void addAndEditStoreTheSpellSettingsAndAnEditWithoutThemClears() {
        stubFeatureSave();
        CharacterClass root = homebrewClass();
        FeatureRequestDTO create = limited(2, RegainAt.SHORT_REST);
        create.setRitualOnly(true);
        create.setAttackRollOnly(true);
        assertThat(ops.addFeature(root, create)).isNull();
        Feature stored = root.getFeatures().get(0);

        assertThat(stored.isRitualOnly()).isTrue();
        assertThat(stored.isAttackRollOnly()).isTrue();
        assertThat(stored.getSpellAccess()).isEqualTo(SpellChoiceAccess.LIMITED);
        assertThat(stored.getSpellUses()).isEqualTo(2);
        assertThat(stored.getSpellRegainAt()).isEqualTo(RegainAt.SHORT_REST);

        FeatureRequestDTO atWill = spells(6, List.of(row(6, 1)));
        atWill.setSpellAccess(SpellChoiceAccess.AT_WILL);
        assertThat(ops.editFeature(root, stored.getId(), atWill)).isNull();

        assertThat(stored.isRitualOnly()).isFalse();
        assertThat(stored.isAttackRollOnly()).isFalse();
        assertThat(stored.getSpellAccess()).isEqualTo(SpellChoiceAccess.AT_WILL);
        assertThat(stored.getSpellUses()).isNull();
        assertThat(stored.getSpellRegainAt()).isNull();

        assertThat(ops.editFeature(root, stored.getId(), spells(6, List.of(row(6, 1))))).isNull();

        assertThat(stored.getSpellAccess()).isNull();
    }

    @Test
    void editFeatureStoresTheSpellClassAndAnEditWithoutItClears() {
        stubFeatureSave();
        CharacterClass warlock = globalClass(5L);
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(warlock));
        CharacterClass root = homebrewClass();
        FeatureRequestDTO create = spells(1, List.of(row(1, 1)));
        create.setSpellClassId(5L);
        assertThat(ops.addFeature(root, create)).isNull();
        Feature stored = root.getFeatures().get(0);
        assertThat(stored.getSpellClass()).isSameAs(warlock);

        assertThat(ops.editFeature(root, stored.getId(), spells(1, List.of(row(1, 1))))).isNull();

        assertThat(stored.getSpellClass()).isNull();
    }

    @Test
    void anotherTypeStoresNoSpellSettings() {
        stubFeatureSave();
        CharacterClass root = homebrewClass();

        assertThat(ops.addFeature(root, request(1, List.of(row(1, 1))))).isNull();

        Feature stored = root.getFeatures().get(0);
        assertThat(stored.isRitualOnly()).isFalse();
        assertThat(stored.isAttackRollOnly()).isFalse();
        assertThat(stored.getSpellAccess()).isNull();
        assertThat(stored.getSpellUses()).isNull();
        assertThat(stored.getSpellRegainAt()).isNull();
    }

    @Test
    void spellsSelectionWithNoSpellClassIdStaysAllowedOnEveryRoot() {
        FeatureRequestDTO request = request(1, List.of(row(1, 1), row(5, 2)));
        request.setSelectionType(SelectionType.SPELLS);
        request.setSpellLevel(0);

        assertThat(ops.selectionProblem(homebrewClass(), request)).isNull();
    }

    @Test
    void spellClassIdAllowedOnFeatRoot() {
        FeatureRequestDTO request = request(1, List.of(row(1, 1)));
        request.setSelectionType(SelectionType.SPELLS);
        request.setSpellLevel(0);
        request.setSpellClassId(5L);

        assertThat(ops.selectionProblem(homebrewFeat(), request)).isNull();
    }

    // --- PROFICIENCY ---

    @Test
    void proficiencySelectionNeedsCategory() {
        FeatureRequestDTO noCategory = request(1, List.of(row(1, 1), row(5, 2)));
        noCategory.setSelectionType(SelectionType.PROFICIENCY);

        assertBadRequest(ops.selectionProblem(homebrewClass(), noCategory),
                "a Proficiency Selection needs a proficiencyCategory");

        FeatureRequestDTO withCategory = request(1, List.of(row(1, 1), row(5, 2)));
        withCategory.setSelectionType(SelectionType.PROFICIENCY);
        withCategory.setProficiencyCategory(ProficiencyCategory.SKILL);

        assertThat(ops.selectionProblem(homebrewClass(), withCategory)).isNull();

        FeatureRequestDTO withAbilities = request(1, List.of(row(1, 1), row(5, 2)));
        withAbilities.setSelectionType(SelectionType.PROFICIENCY);
        withAbilities.setProficiencyCategory(ProficiencyCategory.SKILL);
        withAbilities.setAbilities(List.of(Ability.CON));

        assertBadRequest(ops.selectionProblem(homebrewClass(), withAbilities),
                "abilities, abilityPurpose and allowRepeat belong to an Ability Selection");
    }

    // --- FEAT ---

    @Test
    void featSelectionTakesNoExtraFields() {
        FeatureRequestDTO withSpellLevel = request(1, List.of(row(1, 1)));
        withSpellLevel.setSelectionType(SelectionType.FEAT);
        withSpellLevel.setSpellLevel(0);

        assertBadRequest(ops.selectionProblem(homebrewFeat(), withSpellLevel),
                "spellLevel and spellClassId belong to a Spells Selection");

        FeatureRequestDTO withProficiencyCategory = request(1, List.of(row(1, 1)));
        withProficiencyCategory.setSelectionType(SelectionType.FEAT);
        withProficiencyCategory.setProficiencyCategory(ProficiencyCategory.SKILL);

        assertBadRequest(ops.selectionProblem(homebrewFeat(), withProficiencyCategory),
                "proficiencyCategory belongs to a Proficiency Selection");

        FeatureRequestDTO plain = request(1, List.of(row(1, 1)));
        plain.setSelectionType(SelectionType.FEAT);

        assertThat(ops.selectionProblem(homebrewFeat(), plain)).isNull();
    }

    @Test
    void proficiencyCategoryRejectedOnOtherTypes() {
        FeatureRequestDTO options = request(1, List.of(row(1, 1), row(5, 2)));
        options.setProficiencyCategory(ProficiencyCategory.SKILL);

        assertBadRequest(ops.selectionProblem(homebrewClass(), options),
                "proficiencyCategory belongs to a Proficiency Selection");
    }

    // --- options stay fenced to an Options Selection ---

    @Test
    void optionsOnlyUnderOptionsSelection() {
        FeatureRoot root = homebrewClass();
        Feature choice = new Feature(40L, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        choice.setName("Proficiencies");
        choice.setKind(FeatureKind.CHOICE);
        choice.setSelectionType(SelectionType.PROFICIENCY);
        choice.setProficiencyCategory(ProficiencyCategory.SKILL);
        root.getFeatures().add(choice);
        OptionRequestDTO optionRequest = new OptionRequestDTO("Stealth", "desc", null, null);

        assertBadRequest(ops.addOption(root, 40L, optionRequest), "options can only be added to an Options Selection");
    }

    // --- applySelection sets/clears proficiencyCategory ---

    @Test
    void applySelectionSetsAndClearsCategory() {
        stubFeatureSave();
        CharacterClass proficiencyRoot = homebrewClass();
        FeatureRequestDTO proficiency = request(1, List.of(row(1, 1)));
        proficiency.setSelectionType(SelectionType.PROFICIENCY);
        proficiency.setProficiencyCategory(ProficiencyCategory.SKILL);

        assertThat(ops.addFeature(proficiencyRoot, proficiency)).isNull();

        assertThat(proficiencyRoot.getFeatures().get(0).getProficiencyCategory()).isEqualTo(ProficiencyCategory.SKILL);

        CharacterClass optionsRoot = homebrewClass();
        FeatureRequestDTO options = request(1, List.of(row(1, 1)));

        assertThat(ops.addFeature(optionsRoot, options)).isNull();

        assertThat(optionsRoot.getFeatures().get(0).getProficiencyCategory()).isNull();
    }

    // --- B2: allowed list, grant level, class scope, Expertise precondition ---

    private static final String NEW_FIELDS_MESSAGE =
            "allowedValues, allowedSkillIds, proficiencyLevel, classScope and requiresProficiency"
                    + " belong to a Proficiency Selection";

    private static FeatureRequestDTO proficiency(ProficiencyCategory category) {
        FeatureRequestDTO r = request(1, List.of(row(1, 1)));
        r.setSelectionType(SelectionType.PROFICIENCY);
        r.setProficiencyCategory(category);
        return r;
    }

    private static SkillDefinition skill(long id, String name) {
        SkillDefinition s = new SkillDefinition();
        s.setId(id);
        s.setName(name);
        return s;
    }

    @Test
    void newFieldsNeedProficiency() {
        FeatureRequestDTO level = request(1, List.of(row(1, 1)));
        level.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        assertBadRequest(ops.selectionProblem(homebrewClass(), level), NEW_FIELDS_MESSAGE);

        FeatureRequestDTO values = request(1, List.of(row(1, 1)));
        values.setAllowedValues(List.of("LUTE"));
        assertBadRequest(ops.selectionProblem(homebrewClass(), values), NEW_FIELDS_MESSAGE);

        FeatureRequestDTO skills = request(1, List.of(row(1, 1)));
        skills.setAllowedSkillIds(List.of(1L));
        assertBadRequest(ops.selectionProblem(homebrewClass(), skills), NEW_FIELDS_MESSAGE);

        FeatureRequestDTO scope = request(1, List.of(row(1, 1)));
        scope.setClassScope(ClassScope.FIRST_CLASS);
        assertBadRequest(ops.selectionProblem(homebrewClass(), scope), NEW_FIELDS_MESSAGE);

        FeatureRequestDTO requires = request(1, List.of(row(1, 1)));
        requires.setRequiresProficiency(true);
        assertBadRequest(ops.selectionProblem(homebrewClass(), requires), NEW_FIELDS_MESSAGE);
    }

    @Test
    void skillListUsesSkillIds() {
        FeatureRequestDTO request = proficiency(ProficiencyCategory.SKILL);
        request.setAllowedValues(List.of("LUTE"));

        assertBadRequest(ops.selectionProblem(homebrewClass(), request),
                "a Skill Selection's allowed list uses allowedSkillIds");
    }

    @Test
    void skillIdsOnlyOnSkill() {
        FeatureRequestDTO request = proficiency(ProficiencyCategory.TOOL);
        request.setAllowedSkillIds(List.of(1L));

        assertBadRequest(ops.selectionProblem(homebrewClass(), request),
                "allowedSkillIds belong to a Skill Selection");
    }

    @Test
    void unknownConstant() {
        FeatureRequestDTO request = proficiency(ProficiencyCategory.TOOL);
        request.setAllowedValues(List.of("BANJO"));

        assertBadRequest(ops.selectionProblem(homebrewClass(), request), "allowedValues must be TOOL constants");
    }

    @Test
    void unknownSkill() {
        FeatureRequestDTO request = proficiency(ProficiencyCategory.SKILL);
        request.setAllowedSkillIds(List.of(999999L));

        assertBadRequest(ops.selectionProblem(homebrewClass(), request), "unknown skill in allowedSkillIds");
    }

    @Test
    void duplicateAllowed() {
        FeatureRequestDTO request = proficiency(ProficiencyCategory.TOOL);
        request.setAllowedValues(List.of("LUTE", "LUTE"));

        assertBadRequest(ops.selectionProblem(homebrewClass(), request), "allowed values must be unique");
    }

    @Test
    void levelRange() {
        FeatureRequestDTO request = proficiency(ProficiencyCategory.SKILL);
        request.setProficiencyLevel(ProficencyLevel.HALF);

        assertBadRequest(ops.selectionProblem(homebrewClass(), request),
                "proficiencyLevel must be FULL or EXPERTISE");
    }

    @Test
    void levelOnlyOnSkill() {
        FeatureRequestDTO request = proficiency(ProficiencyCategory.TOOL);
        request.setProficiencyLevel(ProficencyLevel.EXPERTISE);

        assertBadRequest(ops.selectionProblem(homebrewClass(), request),
                "proficiencyLevel is only allowed on a Skill Selection");
    }

    @Test
    void requiresNeedsExpertise() {
        FeatureRequestDTO request = proficiency(ProficiencyCategory.SKILL);
        request.setRequiresProficiency(true);

        assertBadRequest(ops.selectionProblem(homebrewClass(), request),
                "requiresProficiency needs proficiencyLevel EXPERTISE");
    }

    @Test
    void scopeOnlyOnClasses() {
        for (FeatureRoot root : List.of(homebrewSpecies(), new Subclass(40L, homebrewClass(), null, "Champion (Homebrew)"),
                homebrewFeat())) {
            FeatureRequestDTO request = proficiency(ProficiencyCategory.SKILL);
            request.setClassScope(ClassScope.MULTICLASS);

            assertBadRequest(ops.selectionProblem(root, request), "classScope is only allowed on class features");
        }
    }

    @Test
    void picksWithinAllowedList() {
        FeatureRequestDTO request = proficiency(ProficiencyCategory.TOOL);
        request.setAllowedValues(List.of("LUTE", "FLUTE"));
        request.setPickCounts(List.of(row(1, 3)));

        assertBadRequest(ops.selectionProblem(homebrewClass(), request),
                "picks can't exceed the number of allowed values");
    }

    @Test
    void validProficiencyChoice() {
        when(skillDefinitionRepository.findAllById(List.of(1L, 2L)))
                .thenReturn(List.of(skill(1L, "Stealth"), skill(2L, "Arcana")));
        FeatureRequestDTO request = proficiency(ProficiencyCategory.SKILL);
        request.setAllowedSkillIds(List.of(1L, 2L));
        request.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        request.setRequiresProficiency(false);
        request.setClassScope(ClassScope.FIRST_CLASS);
        request.setPickCounts(List.of(row(1, 2)));

        assertThat(ops.selectionProblem(homebrewClass(), request)).isNull();
    }

    @Test
    void scopeAnyIsFineAnywhere() {
        FeatureRequestDTO request = proficiency(ProficiencyCategory.SKILL);
        request.setClassScope(ClassScope.ANY);

        assertThat(ops.selectionProblem(homebrewSpecies(), request)).isNull();
    }

    @Test
    void addFeatureStoresTheProficiencyChoiceFields() {
        stubFeatureSave();
        SkillDefinition stealth = skill(1L, "Stealth");
        SkillDefinition arcana = skill(2L, "Arcana");
        when(skillDefinitionRepository.findAllById(List.of(1L, 2L))).thenReturn(List.of(stealth, arcana));
        CharacterClass root = homebrewClass();
        FeatureRequestDTO request = proficiency(ProficiencyCategory.SKILL);
        request.setAllowedSkillIds(List.of(1L, 2L));
        request.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        request.setRequiresProficiency(true);
        request.setClassScope(ClassScope.MULTICLASS);

        assertThat(ops.addFeature(root, request)).isNull();

        Feature stored = root.getFeatures().get(0);
        assertThat(stored.getProficiencyLevel()).isEqualTo(ProficencyLevel.EXPERTISE);
        assertThat(stored.getClassScope()).isEqualTo(ClassScope.MULTICLASS);
        assertThat(stored.isRequiresProficiency()).isTrue();
        assertThat(stored.getAllowedValues()).extracting(FeatureSelectionValue::getSkillDefinition)
                .containsExactly(stealth, arcana);
        assertThat(stored.getAllowedValues()).allSatisfy(v -> assertThat(v.getFeature()).isSameAs(stored));
    }

    @Test
    void addFeatureStoresAllowedConstants() {
        stubFeatureSave();
        CharacterClass root = homebrewClass();
        FeatureRequestDTO request = proficiency(ProficiencyCategory.TOOL);
        request.setAllowedValues(List.of("LUTE", "FLUTE"));

        assertThat(ops.addFeature(root, request)).isNull();

        assertThat(root.getFeatures().get(0).getAllowedValues())
                .extracting(FeatureSelectionValue::getProficiencyValue).containsExactly("LUTE", "FLUTE");
    }

    @Test
    void editFeatureWithoutTheFieldsClearsThem() {
        stubFeatureSave();
        SkillDefinition stealth = skill(1L, "Stealth");
        when(skillDefinitionRepository.findAllById(List.of(1L))).thenReturn(List.of(stealth));
        CharacterClass root = homebrewClass();
        FeatureRequestDTO create = proficiency(ProficiencyCategory.SKILL);
        create.setAllowedSkillIds(List.of(1L));
        create.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        create.setRequiresProficiency(true);
        create.setClassScope(ClassScope.FIRST_CLASS);
        assertThat(ops.addFeature(root, create)).isNull();
        Feature stored = root.getFeatures().get(0);

        assertThat(ops.editFeature(root, stored.getId(), proficiency(ProficiencyCategory.SKILL))).isNull();

        assertThat(stored.getProficiencyLevel()).isNull();
        assertThat(stored.getClassScope()).isNull();
        assertThat(stored.isRequiresProficiency()).isFalse();
        assertThat(stored.getAllowedValues()).isEmpty();
    }

    @Test
    void editFeatureSwapsTheAllowedList() {
        stubFeatureSave();
        CharacterClass root = homebrewClass();
        FeatureRequestDTO create = proficiency(ProficiencyCategory.TOOL);
        create.setAllowedValues(List.of("LUTE", "FLUTE"));
        assertThat(ops.addFeature(root, create)).isNull();
        Feature stored = root.getFeatures().get(0);

        FeatureRequestDTO edit = proficiency(ProficiencyCategory.TOOL);
        edit.setAllowedValues(List.of("DRUM"));
        assertThat(ops.editFeature(root, stored.getId(), edit)).isNull();

        assertThat(stored.getAllowedValues()).extracting(FeatureSelectionValue::getProficiencyValue)
                .containsExactly("DRUM");
    }

    // --- B2b: second proficiency category, saving-throw grant ---

    private static final String TWO_CATEGORIES_MESSAGE =
            "a two-category Proficiency Selection has no allowed list, grant level or class scope";

    private static FeatureRequestDTO twoCategories() {
        FeatureRequestDTO r = proficiency(ProficiencyCategory.SKILL);
        r.setSecondProficiencyCategory(ProficiencyCategory.TOOL);
        return r;
    }

    private static FeatureRequestDTO scoreIncrease() {
        FeatureRequestDTO r = request(1, List.of(row(1, 1)));
        r.setSelectionType(SelectionType.ABILITY);
        r.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        r.setAbilities(List.of(Ability.STR, Ability.DEX));
        return r;
    }

    @Test
    void secondCategoryNeedsProficiency() {
        FeatureRequestDTO request = request(1, List.of(row(1, 1)));
        request.setSecondProficiencyCategory(ProficiencyCategory.TOOL);

        assertBadRequest(ops.selectionProblem(homebrewClass(), request),
                "secondProficiencyCategory belongs to a Proficiency Selection");
    }

    @Test
    void secondCategoryMustDiffer() {
        FeatureRequestDTO request = proficiency(ProficiencyCategory.SKILL);
        request.setSecondProficiencyCategory(ProficiencyCategory.SKILL);

        assertBadRequest(ops.selectionProblem(homebrewFeat(), request),
                "secondProficiencyCategory must differ from proficiencyCategory");
    }

    @Test
    void twoCategoriesHaveNoList() {
        FeatureRequestDTO skills = twoCategories();
        skills.setAllowedSkillIds(List.of(1L));
        assertBadRequest(ops.selectionProblem(homebrewFeat(), skills), TWO_CATEGORIES_MESSAGE);

        FeatureRequestDTO values = twoCategories();
        values.setAllowedValues(List.of("LUTE"));
        assertBadRequest(ops.selectionProblem(homebrewFeat(), values), TWO_CATEGORIES_MESSAGE);

        FeatureRequestDTO level = twoCategories();
        level.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        assertBadRequest(ops.selectionProblem(homebrewFeat(), level), TWO_CATEGORIES_MESSAGE);

        FeatureRequestDTO scope = twoCategories();
        scope.setClassScope(ClassScope.FIRST_CLASS);
        assertBadRequest(ops.selectionProblem(homebrewFeat(), scope), TWO_CATEGORIES_MESSAGE);

        FeatureRequestDTO requires = twoCategories();
        requires.setRequiresProficiency(true);
        assertBadRequest(ops.selectionProblem(homebrewFeat(), requires), TWO_CATEGORIES_MESSAGE);
    }

    // B2b final review: only the feat derivation honours the two properties,
    // so a class, subclass or species can't hold them (as spellClassId).
    private static List<FeatureRoot> nonFeatRoots() {
        return List.of(homebrewClass(), new Subclass(40L, homebrewClass(), 1L, "Champion (Homebrew)"),
                homebrewSpecies());
    }

    @Test
    void secondCategoryIsFeatOnly() {
        for (FeatureRoot root : nonFeatRoots()) {
            assertBadRequest(ops.selectionProblem(root, twoCategories()),
                    "secondProficiencyCategory is only supported on feats for now");
        }
    }

    @Test
    void savingThrowIsFeatOnly() {
        for (FeatureRoot root : nonFeatRoots()) {
            FeatureRequestDTO request = scoreIncrease();
            request.setGrantsSavingThrow(true);
            assertBadRequest(ops.selectionProblem(root, request),
                    "grantsSavingThrow is only supported on feats for now");
        }
    }

    @Test
    void validTwoCategories() {
        FeatureRequestDTO request = twoCategories();
        request.setPickCounts(List.of(row(1, 3)));

        assertThat(ops.selectionProblem(homebrewFeat(), request)).isNull();
    }

    @Test
    void savingThrowNeedsScoreIncrease() {
        FeatureRequestDTO spellcasting = scoreIncrease();
        spellcasting.setAbilityPurpose(AbilityPurpose.SPELLCASTING);
        spellcasting.setGrantsSavingThrow(true);
        assertBadRequest(ops.selectionProblem(homebrewClass(), spellcasting),
                "grantsSavingThrow belongs to an Ability Selection that increases scores");

        FeatureRequestDTO options = request(1, List.of(row(1, 1)));
        options.setGrantsSavingThrow(true);
        assertBadRequest(ops.selectionProblem(homebrewClass(), options),
                "grantsSavingThrow belongs to an Ability Selection that increases scores");
    }

    @Test
    void validSavingThrow() {
        FeatureRequestDTO request = scoreIncrease();
        request.setGrantsSavingThrow(true);

        assertThat(ops.selectionProblem(homebrewFeat(), request)).isNull();
    }

    @Test
    void addAndEditStoreBothAndAnEditWithoutThemClears() {
        stubFeatureSave();
        Feat root = homebrewFeat();
        assertThat(ops.addFeature(root, twoCategories())).isNull();
        FeatureRequestDTO ability = scoreIncrease();
        ability.setGrantsSavingThrow(true);
        assertThat(ops.addFeature(root, ability)).isNull();
        Feature proficiencyChoice = root.getFeatures().get(0);
        Feature abilityChoice = root.getFeatures().get(1);

        assertThat(proficiencyChoice.getSecondProficiencyCategory()).isEqualTo(ProficiencyCategory.TOOL);
        assertThat(proficiencyChoice.isGrantsSavingThrow()).isFalse();
        assertThat(abilityChoice.isGrantsSavingThrow()).isTrue();
        assertThat(abilityChoice.getSecondProficiencyCategory()).isNull();

        assertThat(ops.editFeature(root, proficiencyChoice.getId(), proficiency(ProficiencyCategory.SKILL))).isNull();
        assertThat(ops.editFeature(root, abilityChoice.getId(), scoreIncrease())).isNull();

        assertThat(proficiencyChoice.getSecondProficiencyCategory()).isNull();
        assertThat(abilityChoice.isGrantsSavingThrow()).isFalse();
    }

    @Test
    void anotherTypeStoresNoProficiencyChoiceFields() {
        stubFeatureSave();
        CharacterClass root = homebrewClass();

        assertThat(ops.addFeature(root, request(1, List.of(row(1, 1))))).isNull();

        Feature stored = root.getFeatures().get(0);
        assertThat(stored.getProficiencyLevel()).isNull();
        assertThat(stored.getClassScope()).isNull();
        assertThat(stored.isRequiresProficiency()).isFalse();
        assertThat(stored.getAllowedValues()).isEmpty();
    }
}
