package org.wolvitor.Classes.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.ConditionEffectRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.ModificationEffectRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.Classes.repos.SpellEffectRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// The kind / option / pick-count rules of FeatureTreeOperations (Subclasses
// Task 3: D1-D5, A4-A6), against an in-memory tree.
@ExtendWith(MockitoExtension.class)
class FeatureTreeOperationsTest {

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
        ops = new FeatureTreeOperations(featureRepository, actionRepository, passiveRepository, rules, catalog, skillDefinitionRepository, null);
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

    private static FeatureRequestDTO request(FeatureKind kind, int level, List<PickCountRowDTO> pickCounts) {
        FeatureRequestDTO r = new FeatureRequestDTO(level, "desc", null, null);
        r.setName("Feature");
        r.setKind(kind);
        r.setPickCounts(pickCounts);
        return r;
    }

    private static CharacterClass homebrewClass() {
        return new CharacterClass(10L, 1L, "Fighter (Homebrew)", new ArrayList<>());
    }

    private static PickCountRowDTO row(int level, int picks) {
        return new PickCountRowDTO(level, picks);
    }

    private static Feature feature(long id, FeatureKind kind, int level, CharacterClass owner) {
        Feature f = new Feature(id, owner, level, "desc", null, null, new ArrayList<>(), new ArrayList<>());
        f.setName("Feature " + id);
        f.setKind(kind);
        owner.getFeatures().add(f);
        return f;
    }

    private static Feature option(long id, Feature parent) {
        Feature o = new Feature(id, null, parent.getLevel(), "option desc", null, null, new ArrayList<>(), new ArrayList<>());
        o.setName("Option " + id);
        o.setKind(FeatureKind.OPTION);
        o.setParentFeature(parent);
        parent.getOptions().add(o);
        return o;
    }

    private static void assertBadRequest(ResponseEntity<?> response, String fragment) {
        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        @SuppressWarnings("unchecked")
        Map<String, String> body = (Map<String, String>) response.getBody();
        assertThat(body.get("message")).contains(fragment);
    }

    // --- 1. kind is required (D18 / A5) ---

    @Test
    void missingKindIsRejected() {
        assertBadRequest(ops.validateFeatureRequest(request(null, 1, null)), "kind is required");
    }

    // --- 2. OPTION is never created through addFeature (A5) ---

    @Test
    void addFeatureRejectsAnOption() {
        CharacterClass root = homebrewClass();

        ResponseEntity<?> response = ops.addFeature(root, request(FeatureKind.OPTION, 3, null));

        assertBadRequest(response, "options are created under a choice feature");
        assertThat(root.getFeatures()).isEmpty();
        verify(featureRepository, never()).save(any());
    }

    // --- 3. pickCounts only (and always) on CHOICE ---

    @Test
    void choiceWithoutPickCountsIsRejected() {
        assertBadRequest(ops.validateFeatureRequest(request(FeatureKind.CHOICE, 3, null)), "pickCounts");
        assertBadRequest(ops.validateFeatureRequest(request(FeatureKind.CHOICE, 3, List.of())), "pickCounts");
    }

    @Test
    void grantedWithPickCountsIsRejected() {
        assertBadRequest(ops.validateFeatureRequest(request(FeatureKind.GRANTED, 1, List.of(row(1, 1)))), "pickCounts");
    }

    // --- 4. the step table (A6) ---

    static Stream<Arguments> invalidStepTables() {
        return Stream.of(
                Arguments.of(List.of(row(1, 1)), "the first pickCounts row must be at the feature's level (3)"),
                Arguments.of(List.of(row(3, 2), row(3, 3)), "pickCounts levels must be strictly increasing"),
                Arguments.of(List.of(row(3, 2), row(5, 1)), "picks can't decrease at a higher level"),
                Arguments.of(List.of(row(3, 0)), "picks must be at least 1"),
                Arguments.of(List.of(row(3, 1), row(21, 2)), "pickCounts levels must be between 1 and 20"));
    }

    @ParameterizedTest
    @MethodSource("invalidStepTables")
    void invalidStepTableIsRejected(List<PickCountRowDTO> rows, String message) {
        assertBadRequest(ops.validateFeatureRequest(request(FeatureKind.CHOICE, 3, rows)), message);
    }

    @Test
    void validStepTableIsSavedAsPickCountRowsInLevelOrder() {
        stubFeatureSave();
        CharacterClass root = homebrewClass();
        FeatureRequestDTO request = request(FeatureKind.CHOICE, 3, List.of(row(3, 2), row(5, 3), row(9, 4)));

        assertThat(ops.validateFeatureRequest(request)).isNull();
        assertThat(ops.addFeature(root, request)).isNull();

        Feature saved = root.getFeatures().get(0);
        assertThat(saved.getKind()).isEqualTo(FeatureKind.CHOICE);
        assertThat(saved.getPickCounts()).extracting(FeaturePickCount::getLevel).containsExactly(3, 5, 9);
        assertThat(saved.getPickCounts()).extracting(FeaturePickCount::getPicks).containsExactly(2, 3, 4);
        assertThat(saved.getPickCounts()).allSatisfy(p -> assertThat(p.getFeature()).isSameAs(saved));
    }

    // --- 5. CHOICE and SUBCLASS_SELECTION have no uses (A4) ---

    @Test
    void choiceOrSubclassSelectionWithUsesIsRejected() {
        FeatureRequestDTO choice = request(FeatureKind.CHOICE, 3, List.of(row(3, 1)));
        choice.setMaxUses(2);
        choice.setRegainAt(RegainAt.LONG_REST);
        FeatureRequestDTO selection = request(FeatureKind.SUBCLASS_SELECTION, 3, null);
        selection.setMaxUses(2);
        selection.setRegainAt(RegainAt.LONG_REST);

        assertBadRequest(ops.validateFeatureRequest(choice), "a choice or subclass selection feature has no uses of its own");
        assertBadRequest(ops.validateFeatureRequest(selection), "a choice or subclass selection feature has no uses of its own");
    }

    // --- 6. one SUBCLASS_SELECTION per class (D5) ---

    @Test
    void firstSubclassSelectionIsAccepted() {
        stubFeatureSave();
        CharacterClass root = homebrewClass();

        assertThat(ops.addFeature(root, request(FeatureKind.SUBCLASS_SELECTION, 3, null))).isNull();

        assertThat(root.getFeatures()).singleElement()
                .satisfies(f -> assertThat(f.getKind()).isEqualTo(FeatureKind.SUBCLASS_SELECTION));
    }

    @Test
    void secondSubclassSelectionOnTheSameClassIsRejected() {
        CharacterClass root = homebrewClass();
        feature(20L, FeatureKind.SUBCLASS_SELECTION, 3, root);

        ResponseEntity<?> response = ops.addFeature(root, request(FeatureKind.SUBCLASS_SELECTION, 5, null));

        assertBadRequest(response, "already has a Subclass Selection");
        assertThat(root.getFeatures()).hasSize(1);
        verify(featureRepository, never()).save(any());
    }

    // --- 7. kind can't change on edit ---

    @Test
    void editFeatureChangingTheKindIsRejected() {
        CharacterClass root = homebrewClass();
        Feature stored = feature(20L, FeatureKind.GRANTED, 3, root);

        ResponseEntity<?> response = ops.editFeature(root, 20L, request(FeatureKind.CHOICE, 3, List.of(row(3, 1))));

        assertBadRequest(response, "kind can't change");
        assertThat(stored.getKind()).isEqualTo(FeatureKind.GRANTED);
        verify(featureRepository, never()).save(any());
    }

    // --- 8. editing a CHOICE's level moves its options and replaces its step table ---

    @Test
    void editingAChoiceLevelMovesItsOptionsAndReplacesThePickCounts() {
        stubFeatureSave();
        CharacterClass root = homebrewClass();
        Feature choice = feature(20L, FeatureKind.CHOICE, 3, root);
        choice.getPickCounts().add(new FeaturePickCount(1L, choice, 3, 1));
        choice.getPickCounts().add(new FeaturePickCount(2L, choice, 6, 2));
        Feature first = option(21L, choice);
        Feature second = option(22L, choice);

        ResponseEntity<?> response = ops.editFeature(root, 20L, request(FeatureKind.CHOICE, 4, List.of(row(4, 2))));

        assertThat(response).isNull();
        assertThat(choice.getLevel()).isEqualTo(4);
        assertThat(first.getLevel()).isEqualTo(4);
        assertThat(second.getLevel()).isEqualTo(4);
        assertThat(choice.getPickCounts()).singleElement().satisfies(p -> {
            assertThat(p.getLevel()).isEqualTo(4);
            assertThat(p.getPicks()).isEqualTo(2);
            assertThat(p.getFeature()).isSameAs(choice);
        });
    }

    // --- 9. addOption ---

    @Test
    void addOptionUnderAChoiceCreatesAnOptionAtTheParentsLevel() {
        stubFeatureSave();
        CharacterClass root = homebrewClass();
        Feature choice = feature(20L, FeatureKind.CHOICE, 3, root);

        ResponseEntity<?> response = ops.addOption(root, 20L, new OptionRequestDTO("  Archery  ", "+2 to ranged attacks", null, null));

        assertThat(response).isNull();
        assertThat(choice.getOptions()).singleElement().satisfies(o -> {
            assertThat(o.getId()).isNotNull();
            assertThat(o.getKind()).isEqualTo(FeatureKind.OPTION);
            assertThat(o.getParentFeature()).isSameAs(choice);
            assertThat(o.getLevel()).isEqualTo(3);
            assertThat(o.getName()).isEqualTo("Archery");
            assertThat(o.getDescription()).isEqualTo("+2 to ranged attacks");
            assertThat(o.getCharacterClass()).isNull();
        });
        assertThat(root.getFeatures()).containsExactly(choice);
    }

    @Test
    void addOptionUnderAMissingFeatureIs404() {
        CharacterClass root = homebrewClass();
        feature(20L, FeatureKind.GRANTED, 3, root);

        ResponseEntity<?> response = ops.addOption(root, 99L, new OptionRequestDTO("Archery", "desc", null, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void addOptionUnderAGrantedFeatureIsRejected() {
        CharacterClass root = homebrewClass();
        Feature granted = feature(20L, FeatureKind.GRANTED, 3, root);

        ResponseEntity<?> response = ops.addOption(root, 20L, new OptionRequestDTO("Archery", "desc", null, null));

        assertBadRequest(response, "options can only be added to a choice feature");
        assertThat(granted.getOptions()).isEmpty();
        verify(featureRepository, never()).save(any());
    }

    @Test
    void addOptionWithABlankNameIsRejected() {
        CharacterClass root = homebrewClass();
        Feature choice = feature(20L, FeatureKind.CHOICE, 3, root);

        ResponseEntity<?> response = ops.addOption(root, 20L, new OptionRequestDTO("   ", "desc", null, null));

        assertBadRequest(response, "name is required");
        assertThat(choice.getOptions()).isEmpty();
    }

    // --- 10. editing an OPTION keeps the parent's level ---

    @Test
    void editingAnOptionChangesItsFieldsButKeepsTheParentsLevel() {
        stubFeatureSave();
        CharacterClass root = homebrewClass();
        Feature choice = feature(20L, FeatureKind.CHOICE, 3, root);
        Feature option = option(21L, choice);
        FeatureRequestDTO request = request(FeatureKind.OPTION, 7, null);
        request.setName("Defense");
        request.setDescription("+1 AC");
        request.setMaxUses(1);
        request.setRegainAt(RegainAt.SHORT_REST);

        assertThat(ops.validateFeatureRequest(request)).isNull();
        assertThat(ops.editFeature(root, 21L, request)).isNull();

        assertThat(option.getName()).isEqualTo("Defense");
        assertThat(option.getDescription()).isEqualTo("+1 AC");
        assertThat(option.getUsesFlat()).isEqualTo(1);
        assertThat(option.getRegainAt()).isEqualTo(RegainAt.SHORT_REST);
        assertThat(option.getLevel()).isEqualTo(3);
    }

    // --- 11. only GRANTED features and OPTIONs carry actions and passives ---

    private static ActionRequestDTO actionRequest() {
        ActionRequestDTO request = new ActionRequestDTO(ActionType.BONUS_ACTION, false, "Second Wind", null,
                null, null, null, null, List.of());
        request.setName("Second Wind");
        return request;
    }

    @Test
    void actionsOnAChoiceOrSubclassSelectionAreRejected() {
        CharacterClass root = homebrewClass();
        Feature choice = feature(20L, FeatureKind.CHOICE, 3, root);
        Feature selection = feature(21L, FeatureKind.SUBCLASS_SELECTION, 3, root);

        assertBadRequest(ops.addAction(root, 20L, actionRequest()), "only granted features and options can have actions");
        assertBadRequest(ops.addAction(root, 21L, actionRequest()), "only granted features and options can have actions");
        assertThat(choice.getActions()).isEmpty();
        assertThat(selection.getActions()).isEmpty();
        verify(actionRepository, never()).save(any());
    }

    @Test
    void passivesOnAChoiceOrSubclassSelectionAreRejected() {
        CharacterClass root = homebrewClass();
        Feature choice = feature(20L, FeatureKind.CHOICE, 3, root);
        Feature selection = feature(21L, FeatureKind.SUBCLASS_SELECTION, 3, root);
        PassiveRequestDTO passive = new PassiveRequestDTO("Aura", "desc", List.of());

        assertBadRequest(ops.addPassive(root, 20L, passive), "only granted features and options can have passives");
        assertBadRequest(ops.addPassive(root, 21L, passive), "only granted features and options can have passives");
        assertThat(choice.getPassives()).isEmpty();
        assertThat(selection.getPassives()).isEmpty();
        verify(passiveRepository, never()).save(any());
    }

    @Test
    void addingAnActionToAnOptionWorks() {
        CharacterClass root = homebrewClass();
        Feature choice = feature(20L, FeatureKind.CHOICE, 3, root);
        Feature option = option(21L, choice);
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> {
            Action a = inv.getArgument(0);
            a.setId(30L);
            return a;
        });

        assertThat(ops.addAction(root, 21L, actionRequest())).isNull();

        assertThat(option.getActions()).singleElement()
                .satisfies(a -> assertThat(a.getFeature()).isSameAs(option));
    }

    // --- 12. options live in the tree ---

    @Test
    void findInTreeFindsAnOption() {
        CharacterClass root = homebrewClass();
        Feature choice = feature(20L, FeatureKind.CHOICE, 3, root);
        Feature option = option(21L, choice);

        assertThat(ops.findInTree(root, 21L)).containsSame(option);
    }

    @Test
    void removingAnOptionDetachesItFromItsChoiceAndDeletesIt() {
        CharacterClass root = homebrewClass();
        Feature choice = feature(20L, FeatureKind.CHOICE, 3, root);
        Feature option = option(21L, choice);
        Feature sibling = option(22L, choice);

        assertThat(ops.removeFeature(root, 21L)).isNull();

        assertThat(choice.getOptions()).containsExactly(sibling);
        assertThat(root.getFeatures()).containsExactly(choice);
        verify(featureRepository).delete(option);
    }

    // --- 13. subclass roots and the level rules (Subclasses Task 5: D6, D7, D13) ---

    private static Subclass subclassRoot() {
        CharacterClass parent = new CharacterClass(11L, null, "Fighter", new ArrayList<>());
        return new Subclass(50L, parent, 1L, "Champion (Nox)");
    }

    private static Feature subclassFeature(long id, FeatureKind kind, int level, Subclass owner) {
        Feature f = new Feature(id, null, level, "desc", null, null, new ArrayList<>(), new ArrayList<>());
        f.setName("Feature " + id);
        f.setKind(kind);
        f.setSubclass(owner);
        owner.getFeatures().add(f);
        return f;
    }

    private static void assertStatus(ResponseEntity<?> response, HttpStatus status, String message) {
        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(status);
        @SuppressWarnings("unchecked")
        Map<String, String> body = (Map<String, String>) response.getBody();
        assertThat(body.get("message")).isEqualTo(message);
    }

    @Test
    void d6AddingASubclassFeatureBelowTheSelectionLevelIsRejected() {
        Subclass root = subclassRoot();
        when(catalog.minimumFeatureLevel(root)).thenReturn(3);

        ResponseEntity<?> response = ops.addFeature(root, request(FeatureKind.GRANTED, 2, null));

        assertStatus(response, HttpStatus.BAD_REQUEST, "subclass features start at level 3 (the Subclass Selection level)");
        assertThat(root.getFeatures()).isEmpty();
        verify(featureRepository, never()).save(any());
    }

    @Test
    void d6AddingAChoiceBelowTheSelectionLevelIsRejectedToo() {
        Subclass root = subclassRoot();
        when(catalog.minimumFeatureLevel(root)).thenReturn(3);

        ResponseEntity<?> response = ops.addFeature(root, request(FeatureKind.CHOICE, 2, List.of(row(2, 1))));

        assertStatus(response, HttpStatus.BAD_REQUEST, "subclass features start at level 3 (the Subclass Selection level)");
        verify(featureRepository, never()).save(any());
    }

    @Test
    void d6AddingASubclassFeatureAtTheSelectionLevelIsAccepted() {
        stubFeatureSave();
        Subclass root = subclassRoot();
        when(catalog.minimumFeatureLevel(root)).thenReturn(3);

        assertThat(ops.addFeature(root, request(FeatureKind.GRANTED, 3, null))).isNull();

        assertThat(root.getFeatures()).singleElement().satisfies(f -> {
            assertThat(f.getLevel()).isEqualTo(3);
            assertThat(f.getSubclass()).isSameAs(root);
            assertThat(f.getCharacterClass()).isNull();
        });
    }

    @Test
    void d6EditingASubclassFeatureBelowTheSelectionLevelIsRejected() {
        Subclass root = subclassRoot();
        Feature stored = subclassFeature(60L, FeatureKind.GRANTED, 3, root);
        when(catalog.minimumFeatureLevel(root)).thenReturn(3);

        ResponseEntity<?> response = ops.editFeature(root, 60L, request(FeatureKind.GRANTED, 2, null));

        assertStatus(response, HttpStatus.BAD_REQUEST, "subclass features start at level 3 (the Subclass Selection level)");
        assertThat(stored.getLevel()).isEqualTo(3);
        verify(featureRepository, never()).save(any());
    }

    @Test
    void d6EditingASubclassOptionIgnoresTheRequestLevel() {
        stubFeatureSave();
        Subclass root = subclassRoot();
        Feature choice = subclassFeature(60L, FeatureKind.CHOICE, 3, root);
        Feature option = option(61L, choice);
        lenient().when(catalog.minimumFeatureLevel(root)).thenReturn(3);

        assertThat(ops.editFeature(root, 61L, request(FeatureKind.OPTION, 1, null))).isNull();

        assertThat(option.getLevel()).isEqualTo(3);
    }

    @Test
    void d7ASubclassSelectionOnASubclassIsRejected() {
        Subclass root = subclassRoot();

        ResponseEntity<?> response = ops.addFeature(root, request(FeatureKind.SUBCLASS_SELECTION, 3, null));

        assertStatus(response, HttpStatus.BAD_REQUEST, "a subclass can't have a Subclass Selection feature");
        assertThat(root.getFeatures()).isEmpty();
        verify(featureRepository, never()).save(any());
    }

    @Test
    void d13AddingASelectionAboveASubclassFeatureIsAConflict() {
        CharacterClass root = homebrewClass();
        when(catalog.lowestSubclassFeatureLevel(root)).thenReturn(Optional.of(3));

        ResponseEntity<?> response = ops.addFeature(root, request(FeatureKind.SUBCLASS_SELECTION, 5, null));

        assertStatus(response, HttpStatus.CONFLICT,
                "the Subclass Selection can't be above level 3: a subclass feature starts there");
        assertThat(root.getFeatures()).isEmpty();
        verify(featureRepository, never()).save(any());
    }

    @Test
    void d13AddingASelectionAtTheLowestSubclassFeatureLevelIsAccepted() {
        stubFeatureSave();
        CharacterClass root = homebrewClass();
        when(catalog.lowestSubclassFeatureLevel(root)).thenReturn(Optional.of(3));

        assertThat(ops.addFeature(root, request(FeatureKind.SUBCLASS_SELECTION, 3, null))).isNull();

        assertThat(root.getFeatures()).hasSize(1);
    }

    @Test
    void d13RaisingTheSelectionAboveASubclassFeatureIsAConflict() {
        CharacterClass root = homebrewClass();
        Feature selection = feature(20L, FeatureKind.SUBCLASS_SELECTION, 3, root);
        when(catalog.lowestSubclassFeatureLevel(root)).thenReturn(Optional.of(4));

        ResponseEntity<?> response = ops.editFeature(root, 20L, request(FeatureKind.SUBCLASS_SELECTION, 5, null));

        assertStatus(response, HttpStatus.CONFLICT,
                "the Subclass Selection can't be above level 4: a subclass feature starts there");
        assertThat(selection.getLevel()).isEqualTo(3);
        verify(featureRepository, never()).save(any());
    }

    @Test
    void d13RaisingTheSelectionUpToTheLowestSubclassFeatureIsAccepted() {
        stubFeatureSave();
        CharacterClass root = homebrewClass();
        Feature selection = feature(20L, FeatureKind.SUBCLASS_SELECTION, 3, root);
        when(catalog.lowestSubclassFeatureLevel(root)).thenReturn(Optional.of(4));

        assertThat(ops.editFeature(root, 20L, request(FeatureKind.SUBCLASS_SELECTION, 4, null))).isNull();

        assertThat(selection.getLevel()).isEqualTo(4);
    }

    @Test
    void d13RemovingTheSelectionOfAClassWithSubclassesIsAConflict() {
        CharacterClass root = homebrewClass();
        Feature selection = feature(20L, FeatureKind.SUBCLASS_SELECTION, 3, root);
        when(catalog.hasOwnSubclasses(root)).thenReturn(true);

        ResponseEntity<?> response = ops.removeFeature(root, 20L);

        assertStatus(response, HttpStatus.CONFLICT,
                "this class has subclasses; delete them before removing its Subclass Selection");
        assertThat(root.getFeatures()).containsExactly(selection);
        verify(featureRepository, never()).delete(any());
    }

    @Test
    void d13RemovingTheSelectionOfAClassWithoutSubclassesWorks() {
        CharacterClass root = homebrewClass();
        Feature selection = feature(20L, FeatureKind.SUBCLASS_SELECTION, 3, root);
        when(catalog.hasOwnSubclasses(root)).thenReturn(false);

        assertThat(ops.removeFeature(root, 20L)).isNull();

        assertThat(root.getFeatures()).isEmpty();
        verify(featureRepository).delete(selection);
    }

    // A6 on OPTION edits: an OPTION has no step table of its own.
    @Test
    void editingAnOptionWithPickCountsIsRejected() {
        FeatureRequestDTO request = request(FeatureKind.OPTION, 1, List.of(row(1, 1)));

        assertBadRequest(ops.validateFeatureRequest(request), "pickCounts are only allowed on a choice feature");
    }

    // D13's edit check guards only the Subclass Selection: a GRANTED feature
    // may sit above the lowest subclass feature.
    @Test
    void d13EditingAGrantedFeatureAboveTheLowestSubclassFeatureIsAccepted() {
        stubFeatureSave();
        CharacterClass root = homebrewClass();
        Feature granted = feature(20L, FeatureKind.GRANTED, 3, root);
        lenient().when(catalog.lowestSubclassFeatureLevel(root)).thenReturn(Optional.of(2));

        assertThat(ops.editFeature(root, 20L, request(FeatureKind.GRANTED, 6, null))).isNull();

        assertThat(granted.getLevel()).isEqualTo(6);
    }

    // --- feats Task 3: Selection types and nesting stay on feats (D6, D7, D22) ---

    private static FeatureRequestDTO abilitySelection() {
        FeatureRequestDTO r = request(FeatureKind.CHOICE, 1, List.of(row(1, 1)));
        r.setSelectionType(SelectionType.ABILITY);
        r.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        r.setAbilities(List.of(Ability.CON));
        return r;
    }

    // Seeding spec D4 (model-extensions Task 7): the feats-only gate is
    // gone -- every SelectionType is now allowed on every FeatureRoot.
    @Test
    void aClassOrSpeciesChoiceCanNowBeAnAbilityOrSpellsSelection() { // D7 superseded by seeding spec D4 [mutate]
        stubFeatureSave();
        FeatureRequestDTO spells = request(FeatureKind.CHOICE, 1, List.of(row(1, 1)));
        spells.setSelectionType(SelectionType.SPELLS);
        spells.setSpellLevel(0);
        CharacterClass classRoot = homebrewClass();
        Species speciesRoot = new Species(20L, 1L, null, "Goblin");

        assertThat(ops.addFeature(classRoot, abilitySelection())).isNull();
        assertThat(ops.addFeature(speciesRoot, spells)).isNull();

        assertThat(classRoot.getFeatures().get(0).getSelectionType()).isEqualTo(SelectionType.ABILITY);
        assertThat(speciesRoot.getFeatures().get(0).getSelectionType()).isEqualTo(SelectionType.SPELLS);
    }

    @Test
    void aChoiceWithoutASelectionTypeIsAnOptionsSelection() { // D22
        stubFeatureSave();
        CharacterClass root = homebrewClass();

        assertThat(ops.addFeature(root, request(FeatureKind.CHOICE, 1, List.of(row(1, 1))))).isNull();

        assertThat(root.getFeatures().get(0).getSelectionType()).isEqualTo(SelectionType.OPTIONS);
    }

    @Test
    void nestedSelectionsExistOnFeatsOnly() { // D6 [mutate]
        CharacterClass root = homebrewClass();
        Feature choice = feature(11L, FeatureKind.CHOICE, 1, root);
        Feature option = option(12L, choice);

        assertBadRequest(ops.addSelection(root, option.getId(), request(FeatureKind.CHOICE, 1, List.of(row(1, 1))), null),
                "nested Selections exist on feats only");
    }

    // --- backgrounds C1 Task 1: a background's tree is flat and feat-only features stay off it ---

    @Test
    void backgroundCantHaveASubclassSelection() {
        Background root = new Background();
        root.setId(40L);
        root.setCampaignId(1L);

        assertBadRequest(ops.addFeature(root, request(FeatureKind.SUBCLASS_SELECTION, 1, null)),
                "a background can't have a Subclass Selection feature");
        assertThat(root.getFeatures()).isEmpty();
    }

    @Test
    void nestedSelectionIsRefusedOnABackground() {
        Background root = new Background();
        root.setId(40L);
        root.setCampaignId(1L);
        Feature choice = new Feature(41L, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        choice.setKind(FeatureKind.CHOICE);
        choice.setBackground(root);
        root.getFeatures().add(choice);
        Feature option = option(42L, choice);

        assertBadRequest(ops.addSelection(root, option.getId(), request(FeatureKind.CHOICE, 1, List.of(row(1, 1))), null),
                "nested Selections exist on feats only");
    }

    @Test
    void grantsSavingThrowIsRefusedOnABackground() {
        Background root = new Background();
        root.setId(40L);
        root.setCampaignId(1L);
        FeatureRequestDTO request = abilitySelection();
        request.setGrantsSavingThrow(true);

        assertBadRequest(ops.addFeature(root, request), "grantsSavingThrow is only supported on feats");
    }

    @Test
    void aFeatureOfABackgroundHasThatRoot() {
        Background root = new Background();
        Feature feature = new Feature(41L, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        feature.setBackground(root);

        assertThat(feature.root()).isSameAs(root);
    }

    @Test
    void findInTreeFindsAnOptionOfANestedSelection() { // D6
        Feat feat = new Feat(30L, 1L, "Magic Initiate");
        Feature selection = new Feature(31L, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        selection.setKind(FeatureKind.CHOICE);
        selection.setFeat(feat);
        feat.getFeatures().add(selection);
        Feature wizard = option(32L, selection);
        Feature cantrips = new Feature(33L, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        cantrips.setKind(FeatureKind.CHOICE);
        cantrips.setParentFeature(wizard);
        wizard.getOptions().add(cantrips);
        Feature focus = option(34L, cantrips);

        assertThat(ops.findInTree(feat, 34L)).contains(focus);
        assertThat(ops.findInTree(feat, 33L)).contains(cantrips);
    }
}
