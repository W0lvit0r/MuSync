package org.wolvitor.Classes.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeatureUseRow;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.UseRowDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.UsesSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

// The uses-formula validation matrix (model-extensions Task 4):
// FeatureTreeOperations.validateUses replaces the old (Integer maxUses,
// RegainAt regainAt) overload with the five formula fields, while keeping
// the legacy maxUses request shape mapped to (FLAT, that value) exactly as
// before -- FeatureTreeOperationsTest and every other existing caller of the
// legacy shape must stay green unchanged.
@ExtendWith(MockitoExtension.class)
class FeatureUsesValidationTest {

    @Mock
    private FeatureRepository featureRepository;
    @Mock
    private ActionRepository actionRepository;
    @Mock
    private PassiveRepository passiveRepository;
    @Mock
    private ActionPassiveRules actionPassiveRules;
    @Mock
    private SubclassCatalog catalog;
    @Mock
    private org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository skillDefinitionRepository;

    private FeatureTreeOperations ops;

    @BeforeEach
    void setUp() {
        ops = new FeatureTreeOperations(featureRepository, actionRepository, passiveRepository, actionPassiveRules, catalog, skillDefinitionRepository, null);
    }

    private static FeatureRequestDTO base() {
        FeatureRequestDTO r = new FeatureRequestDTO(1, "desc", null, null);
        r.setName("Feature");
        r.setKind(FeatureKind.GRANTED);
        return r;
    }

    private static void assertBadRequest(ResponseEntity<?> response, String message) {
        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        @SuppressWarnings("unchecked")
        Map<String, String> body = (Map<String, String>) response.getBody();
        assertThat(body.get("message")).isEqualTo(message);
    }

    @Test
    void legacyMaxUsesStillValidatesAsFlat() {
        ResponseEntity<?> response = ops.validateUses(2, null, null, null, null, null, RegainAt.LONG_REST);
        assertThat(response).isNull();
    }

    @Test
    void legacyMaxUsesAndFormulaAreExclusive() {
        ResponseEntity<?> response = ops.validateUses(2, UsesSource.FLAT, null, null, null, null, RegainAt.LONG_REST);
        assertBadRequest(response, "maxUses and the uses formula are mutually exclusive");
    }

    // M1: usesFlat alone -- no usesSource -- must also trip the exclusivity
    // check; before the fix, formulaSent (used here) never looked at
    // usesFlat, so maxUses:2 + usesFlat:5 slipped past this check entirely.
    @Test
    void legacyMaxUsesAndUsesFlatAloneAreAlsoExclusive() {
        ResponseEntity<?> response = ops.validateUses(2, null, 5, null, null, null, null);
        assertBadRequest(response, "maxUses and the uses formula are mutually exclusive");
    }

    @Test
    void formulaRequiresRegainAt() {
        ResponseEntity<?> response = ops.validateUses(null, UsesSource.FLAT, 2, null, null, null, null);
        assertBadRequest(response, "regainAt is required when uses are set");
    }

    @Test
    void regainAtRequiresFormula() {
        ResponseEntity<?> response = ops.validateUses(null, null, null, null, null, null, RegainAt.LONG_REST);
        assertBadRequest(response, "uses are required when regainAt is set");
    }

    @Test
    void flatRequiresPositiveFlatValue() {
        assertBadRequest(
                ops.validateUses(null, UsesSource.FLAT, null, null, null, null, RegainAt.LONG_REST),
                "usesFlat is required when usesSource is FLAT");
        assertBadRequest(
                ops.validateUses(null, UsesSource.FLAT, 0, null, null, null, RegainAt.LONG_REST),
                "usesFlat must be a positive integer");
        assertBadRequest(
                ops.validateUses(null, UsesSource.FLAT, 2, Ability.STR, null, null, RegainAt.LONG_REST),
                "usesAbility must be omitted when usesSource is FLAT");
        assertBadRequest(
                ops.validateUses(null, UsesSource.FLAT, 2, null, 2, null, RegainAt.LONG_REST),
                "usesPerLevelMultiplier must be omitted when usesSource is FLAT");
    }

    @Test
    void abilityModifierRules() {
        assertBadRequest(
                ops.validateUses(null, UsesSource.ABILITY_MODIFIER, null, null, null, null, RegainAt.LONG_REST),
                "usesAbility is required when usesSource is ABILITY_MODIFIER");
        assertBadRequest(
                ops.validateUses(null, UsesSource.ABILITY_MODIFIER, -1, Ability.WIS, null, null, RegainAt.LONG_REST),
                "usesFlat must be zero or positive when usesSource is ABILITY_MODIFIER");
        assertThat(ops.validateUses(null, UsesSource.ABILITY_MODIFIER, null, Ability.WIS, null, null, RegainAt.LONG_REST))
                .isNull();
        assertBadRequest(
                ops.validateUses(null, UsesSource.ABILITY_MODIFIER, null, Ability.WIS, 2, null, RegainAt.LONG_REST),
                "usesPerLevelMultiplier must be omitted when usesSource is ABILITY_MODIFIER");
    }

    @Test
    void perLevelRules() {
        assertBadRequest(
                ops.validateUses(null, UsesSource.PER_LEVEL, null, null, null, null, RegainAt.LONG_REST),
                "usesPerLevelMultiplier is required when usesSource is PER_LEVEL");
        assertBadRequest(
                ops.validateUses(null, UsesSource.PER_LEVEL, null, null, 0, null, RegainAt.LONG_REST),
                "usesPerLevelMultiplier must be a positive integer");
        assertBadRequest(
                ops.validateUses(null, UsesSource.PER_LEVEL, 1, null, 2, null, RegainAt.LONG_REST),
                "usesFlat must be omitted when usesSource is PER_LEVEL");
        assertBadRequest(
                ops.validateUses(null, UsesSource.PER_LEVEL, null, Ability.WIS, 2, null, RegainAt.LONG_REST),
                "usesAbility must be omitted when usesSource is PER_LEVEL");
    }

    @Test
    void useRowRules() {
        assertBadRequest(
                ops.validateUses(null, null, null, null, null, List.of(new UseRowDTO(1, 5)), null),
                "useRows need a uses formula");

        assertBadRequest(
                ops.validateUses(null, UsesSource.FLAT, 2, null, null, List.of(new UseRowDTO(0, 5)), RegainAt.LONG_REST),
                "use row levels must be between 1 and 20");
        assertBadRequest(
                ops.validateUses(null, UsesSource.FLAT, 2, null, null, List.of(new UseRowDTO(21, 5)), RegainAt.LONG_REST),
                "use row levels must be between 1 and 20");
        assertBadRequest(
                ops.validateUses(null, UsesSource.FLAT, 2, null, null,
                        List.of(new UseRowDTO(5, 5), new UseRowDTO(5, 6)), RegainAt.LONG_REST),
                "use row levels must be strictly increasing");
        assertThat(ops.validateUses(null, UsesSource.FLAT, 2, null, null,
                        List.of(new UseRowDTO(5, null)), RegainAt.LONG_REST))
                .isNull();
        assertBadRequest(
                ops.validateUses(null, UsesSource.FLAT, 2, null, null, List.of(new UseRowDTO(5, 0)), RegainAt.LONG_REST),
                "a use row's maxUses must be at least 1, or null for unlimited");
    }

    // --- I3: editing a formula-only feature without resending the formula
    // fields must not silently downgrade it (FeatureTreeOperations.editFeature) ---

    private static CharacterClass homebrewClass() {
        return new CharacterClass(10L, 1L, "Fighter (Homebrew)", new ArrayList<>());
    }

    private static Feature feature(long id, CharacterClass owner) {
        Feature f = new Feature(id, owner, 1, "desc", null, null, new ArrayList<>(), new ArrayList<>());
        f.setName("Feature " + id);
        f.setKind(FeatureKind.GRANTED);
        owner.getFeatures().add(f);
        return f;
    }

    @Test
    void editingAnAbilityModifierFeatureWithNoUsesFieldsIsRejected() {
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        feat.setUsesSource(UsesSource.ABILITY_MODIFIER);
        feat.setUsesAbility(Ability.WIS);
        feat.setRegainAt(RegainAt.LONG_REST);

        FeatureRequestDTO request = base();
        // No uses fields sent at all -- a legacy-only client editing just
        // the name/description.

        assertBadRequest(ops.editFeature(root, 20L, request),
                "this feature uses a uses formula; resend it with the formula fields");
    }

    @Test
    void editingAFeatureWithUseRowsButLegacyMaxUsesOnlyIsRejected() {
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        feat.setUsesSource(UsesSource.FLAT);
        feat.setUsesFlat(3);
        feat.setRegainAt(RegainAt.LONG_REST);
        feat.getUseRows().add(new FeatureUseRow(null, feat, 5, 4));

        FeatureRequestDTO request = base();
        request.setMaxUses(3);
        request.setRegainAt(RegainAt.LONG_REST);

        assertBadRequest(ops.editFeature(root, 20L, request),
                "this feature uses a uses formula; resend it with the formula fields");
    }

    @Test
    void editingAFormulaFeatureWithFormulaFieldsBehavesAsToday() {
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        feat.setUsesSource(UsesSource.ABILITY_MODIFIER);
        feat.setUsesAbility(Ability.WIS);
        feat.setRegainAt(RegainAt.LONG_REST);
        when(featureRepository.save(any(Feature.class))).thenAnswer(inv -> inv.getArgument(0));

        FeatureRequestDTO request = base();
        request.setUsesSource(UsesSource.PER_LEVEL);
        request.setUsesPerLevelMultiplier(2);
        request.setRegainAt(RegainAt.SHORT_REST);

        assertThat(ops.editFeature(root, 20L, request)).isNull();
        assertThat(feat.getUsesSource()).isEqualTo(UsesSource.PER_LEVEL);
        assertThat(feat.getUsesPerLevelMultiplier()).isEqualTo(2);
    }

    @Test
    void editingALegacyOnlyFeatureWithNoFormulaFieldsStaysAllowed() {
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        feat.setUsesSource(UsesSource.FLAT);
        feat.setUsesFlat(3);
        feat.setRegainAt(RegainAt.LONG_REST);
        when(featureRepository.save(any(Feature.class))).thenAnswer(inv -> inv.getArgument(0));

        FeatureRequestDTO request = base();
        request.setMaxUses(5);
        request.setRegainAt(RegainAt.SHORT_REST);

        assertThat(ops.editFeature(root, 20L, request)).isNull();
        assertThat(feat.getUsesFlat()).isEqualTo(5);
    }

    // --- clearUses: the explicit "remove this feature's uses" edit. Without
    // it, the I3 guard above leaves a DM no way to drop a formula-based use
    // count: a request with no uses fields is exactly what it rejects. ---

    private static Feature formulaFeatureWithRows(CharacterClass root) {
        Feature feat = feature(20L, root);
        feat.setUsesSource(UsesSource.ABILITY_MODIFIER);
        feat.setUsesAbility(Ability.WIS);
        feat.setUsesFlat(1);
        feat.setRegainAt(RegainAt.LONG_REST);
        feat.getUseRows().add(new FeatureUseRow(null, feat, 5, 4));
        return feat;
    }

    @Test
    void clearUsesRemovesAFormulaFeaturesUsesEntirely() {
        CharacterClass root = homebrewClass();
        Feature feat = formulaFeatureWithRows(root);
        when(featureRepository.save(any(Feature.class))).thenAnswer(inv -> inv.getArgument(0));

        FeatureRequestDTO request = base();
        request.setClearUses(true);

        assertThat(ops.validateFeatureRequest(request)).isNull();
        assertThat(ops.editFeature(root, 20L, request)).isNull();
        assertThat(feat.getUsesSource()).isNull();
        assertThat(feat.getUsesFlat()).isNull();
        assertThat(feat.getUsesAbility()).isNull();
        assertThat(feat.getUsesPerLevelMultiplier()).isNull();
        assertThat(feat.getRegainAt()).isNull();
        assertThat(feat.getUseRows()).isEmpty();
    }

    @Test
    void clearUsesFalseStillHitsTheFormulaGuard() {
        CharacterClass root = homebrewClass();
        formulaFeatureWithRows(root);

        FeatureRequestDTO request = base();
        request.setClearUses(false);

        assertBadRequest(ops.editFeature(root, 20L, request),
                "this feature uses a uses formula; resend it with the formula fields");
    }

    @Test
    void clearUsesTogetherWithAnyUsesFieldIsRejected() {
        FeatureRequestDTO withMaxUses = base();
        withMaxUses.setClearUses(true);
        withMaxUses.setMaxUses(2);
        withMaxUses.setRegainAt(RegainAt.LONG_REST);
        assertBadRequest(ops.validateFeatureRequest(withMaxUses),
                "clearUses must be sent without any uses fields");

        FeatureRequestDTO withFormula = base();
        withFormula.setClearUses(true);
        withFormula.setUsesSource(UsesSource.PER_LEVEL);
        withFormula.setUsesPerLevelMultiplier(1);
        withFormula.setRegainAt(RegainAt.LONG_REST);
        assertBadRequest(ops.validateFeatureRequest(withFormula),
                "clearUses must be sent without any uses fields");

        FeatureRequestDTO withRegainOnly = base();
        withRegainOnly.setClearUses(true);
        withRegainOnly.setRegainAt(RegainAt.LONG_REST);
        assertBadRequest(ops.validateFeatureRequest(withRegainOnly),
                "clearUses must be sent without any uses fields");
    }

    @Test
    void clearUsesOnAFeatureWithNoUsesIsAHarmlessNoOp() {
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        when(featureRepository.save(any(Feature.class))).thenAnswer(inv -> inv.getArgument(0));

        FeatureRequestDTO request = base();
        request.setClearUses(true);

        assertThat(ops.editFeature(root, 20L, request)).isNull();
        assertThat(feat.getUsesSource()).isNull();
    }

    @Test
    void choiceAndSubclassSelectionStillRejectUses() {
        FeatureRequestDTO request = base();
        request.setKind(FeatureKind.CHOICE);
        request.setUsesSource(UsesSource.FLAT);
        request.setUsesFlat(2);
        request.setRegainAt(RegainAt.LONG_REST);

        ResponseEntity<?> response = ops.validateFeatureRequest(request);
        assertBadRequest(response, "a choice or subclass selection feature has no uses of its own");
    }
}
