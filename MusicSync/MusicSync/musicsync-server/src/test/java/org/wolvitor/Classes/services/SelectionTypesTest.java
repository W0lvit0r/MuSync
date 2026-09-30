package org.wolvitor.Classes.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeatureRoot;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.repos.ActionRepository;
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
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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

    private long nextId;
    private FeatureTreeOperations ops;

    @BeforeEach
    void setUp() {
        nextId = 100L;
        ActionPassiveRules rules = new ActionPassiveRules(actionRepository, modificationEffectRepository,
                conditionEffectRepository, spellEffectRepository, skillDefinitionRepository, spellRepository, proficiencyEffectRepository);
        ops = new FeatureTreeOperations(featureRepository, actionRepository, passiveRepository, rules, catalog);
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

    // --- I2: spellClassId is feat-only for now ---

    @Test
    void spellClassIdRejectedOnNonFeatRoots() {
        FeatureRequestDTO onClass = request(1, List.of(row(1, 1), row(5, 2)));
        onClass.setSelectionType(SelectionType.SPELLS);
        onClass.setSpellLevel(0);
        onClass.setSpellClassId(5L);

        assertBadRequest(ops.selectionProblem(homebrewClass(), onClass),
                "spellClassId is only supported on feats for now");

        FeatureRequestDTO onSpecies = request(1, List.of(row(1, 1), row(5, 2)));
        onSpecies.setSelectionType(SelectionType.SPELLS);
        onSpecies.setSpellLevel(0);
        onSpecies.setSpellClassId(5L);

        assertBadRequest(ops.selectionProblem(homebrewSpecies(), onSpecies),
                "spellClassId is only supported on feats for now");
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
}
