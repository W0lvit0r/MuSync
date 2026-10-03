package org.wolvitor.Classes.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.entities.DamageScalingRow;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.ConditionEffectRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.ModificationEffectRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.Classes.repos.SpellEffectRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.DamageRequestDTO;
import org.wolvitor.dtos.Classes.DamageScalingRowDTO;
import org.wolvitor.dtos.Classes.ModificationEffectRequestDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.EffectType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.TimeUnit;
import org.wolvitor.enums.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

// Task 6: damage scaling rows (seeding spec D7) and ValueSource.LEVEL
// passthrough. Fixture style copied from UseCostValidationTest (both
// ActionPassiveRules directly and FeatureTreeOperations for the addEffect
// path).
@ExtendWith(MockitoExtension.class)
class DamageScalingValidationTest {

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
    private CampaignRepository campaignRepository;
    @Mock
    private CatalogItemRepository catalogItemRepository;

    private ActionPassiveRules rules;
    private FeatureTreeOperations ops;

    @BeforeEach
    void setUp() {
        rules = new ActionPassiveRules(actionRepository, modificationEffectRepository,
                conditionEffectRepository, spellEffectRepository, skillDefinitionRepository, spellRepository, proficiencyEffectRepository);
        ops = new FeatureTreeOperations(featureRepository, actionRepository, passiveRepository, rules, catalog, skillDefinitionRepository, null);
    }

    private static void assertBadRequest(ResponseEntity<?> response, String message) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", message));
    }

    private static DamageRequestDTO damage() {
        return new DamageRequestDTO(DamageDie.D6, 1, null, DamageTypes.SLASHING);
    }

    private static ActionRequestDTO attackRequest(DamageRequestDTO... damages) {
        ActionRequestDTO request = new ActionRequestDTO(ActionType.ACTION, true, "Swing", null,
                Ability.STR, 5, 1, TimeUnit.ROUNDS, List.of(damages));
        request.setName("Swing");
        return request;
    }

    // --- scaling row validation (ActionPassiveRules.validateActionRequest) ---

    @Test
    void rowsAreOptional() {
        ActionRequestDTO request = attackRequest(damage());

        assertThat(rules.validateActionRequest(request)).isNull();
    }

    @Test
    void rowsNeedAClassLevel() {
        DamageRequestDTO d = damage();
        d.setScalingRows(List.of(new DamageScalingRowDTO(null, 1, null, null)));

        assertBadRequest(rules.validateActionRequest(attackRequest(d)), "every scaling row needs a classLevel");
    }

    @Test
    void rowLevelsTwoToTwenty() {
        DamageRequestDTO tooLow = damage();
        tooLow.setScalingRows(List.of(new DamageScalingRowDTO(1, 2, null, null)));
        assertBadRequest(rules.validateActionRequest(attackRequest(tooLow)),
                "scaling rows start at class level 2 (level 1 is the base damage)");

        DamageRequestDTO tooHigh = damage();
        tooHigh.setScalingRows(List.of(new DamageScalingRowDTO(21, 2, null, null)));
        assertBadRequest(rules.validateActionRequest(attackRequest(tooHigh)),
                "scaling row levels must be between 2 and 20");
    }

    @Test
    void rowLevelsStrictlyIncrease() {
        DamageRequestDTO d = damage();
        d.setScalingRows(List.of(
                new DamageScalingRowDTO(5, 2, null, null),
                new DamageScalingRowDTO(5, 3, null, null)));

        assertBadRequest(rules.validateActionRequest(attackRequest(d)),
                "scaling row levels must be strictly increasing");
    }

    @Test
    void rowNeedsAtLeastOneChange() {
        DamageRequestDTO d = damage();
        d.setScalingRows(List.of(new DamageScalingRowDTO(5, null, null, null)));

        assertBadRequest(rules.validateActionRequest(attackRequest(d)),
                "a scaling row must change amount, die or flatDamage");
    }

    // --- buildDamages copies rows onto the entity ---

    @Test
    void buildDamagesBuildsRows() {
        DamageRequestDTO d = damage();
        d.setScalingRows(List.of(
                new DamageScalingRowDTO(2, 1, null, null),
                new DamageScalingRowDTO(5, null, DamageDie.D8, null),
                new DamageScalingRowDTO(11, null, null, 3)));

        List<Damage> built = rules.buildDamages(List.of(d), null);

        assertThat(built).singleElement().satisfies(damage -> {
            assertThat(damage.getScalingRows()).extracting(DamageScalingRow::getClassLevel)
                    .containsExactly(2, 5, 11);
            assertThat(damage.getScalingRows()).extracting(DamageScalingRow::getDamage)
                    .containsOnly(damage);
            assertThat(damage.getScalingRows()).extracting(DamageScalingRow::getAmount)
                    .containsExactly(1, null, null);
            assertThat(damage.getScalingRows()).extracting(DamageScalingRow::getDie)
                    .containsExactly(null, DamageDie.D8, null);
            assertThat(damage.getScalingRows()).extracting(DamageScalingRow::getFlatDamage)
                    .containsExactly(null, null, 3);
        });
    }

    // --- I3: applyActionEdit's damages rebuild carries scalingRows across
    // when the request row's scalingRows is null (unchanged); an explicit
    // [] still clears them. Matched by list position, same as damages are
    // already correlated between request and entity. ---

    @Test
    void editActionWithNullScalingRowsKeepsExistingRows() {
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        Action action = new Action(30L, feat, ActionType.ACTION, true, "Swing", null, Ability.STR, 5, 1,
                TimeUnit.ROUNDS, new ArrayList<>());
        action.setName("Swing");
        Damage existingDamage = new Damage(60L, action, DamageDie.D6, 1, null, DamageTypes.SLASHING);
        existingDamage.getScalingRows().add(new DamageScalingRow(null, existingDamage, 5, 2, null, null));
        action.getDamages().add(existingDamage);
        feat.getActions().add(action);
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> inv.getArgument(0));

        // scalingRows left unset (null) on the request row -- the edit
        // doesn't mention scaling at all.
        ActionRequestDTO request = attackRequest(damage());

        assertThat(ops.editAction(root, 20L, 30L, request)).isNull();

        assertThat(action.getDamages()).singleElement()
                .satisfies(d -> assertThat(d.getScalingRows()).extracting(DamageScalingRow::getClassLevel)
                        .containsExactly(5));
    }

    @Test
    void editActionWithExplicitEmptyScalingRowsClearsExistingRows() {
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        Action action = new Action(30L, feat, ActionType.ACTION, true, "Swing", null, Ability.STR, 5, 1,
                TimeUnit.ROUNDS, new ArrayList<>());
        action.setName("Swing");
        Damage existingDamage = new Damage(60L, action, DamageDie.D6, 1, null, DamageTypes.SLASHING);
        existingDamage.getScalingRows().add(new DamageScalingRow(null, existingDamage, 5, 2, null, null));
        action.getDamages().add(existingDamage);
        feat.getActions().add(action);
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> inv.getArgument(0));

        DamageRequestDTO editedDamage = damage();
        editedDamage.setScalingRows(List.of());
        ActionRequestDTO request = attackRequest(editedDamage);

        assertThat(ops.editAction(root, 20L, 30L, request)).isNull();

        assertThat(action.getDamages()).singleElement()
                .satisfies(d -> assertThat(d.getScalingRows()).isEmpty());
    }

    // --- ValueSource.LEVEL on ModificationEffect (validateModificationEffectRequest via addEffect) ---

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

    private static Passive passiveOn(Feature feature) {
        Passive passive = new Passive(40L, feature, "Innate Casting", "desc", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>());
        feature.getPassives().add(passive);
        return passive;
    }

    private static ModificationEffectRequestDTO levelModification() {
        ModificationEffectRequestDTO request = new ModificationEffectRequestDTO();
        request.setEffectType(EffectType.MODIFICATION);
        request.setTargetType(ModificationTargetType.ADJUSTABLE_VALUE);
        request.setAdjustableValue(AdjustableValue.STRENGTH);
        request.setType(ModificationType.BONUS);
        request.setValueSource(ValueSource.LEVEL);
        request.setLabel("Rage Damage");
        return request;
    }

    @Test
    void modificationEffectAcceptsLevelSource() {
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        Passive passive = passiveOn(feat);

        ModificationEffectRequestDTO withFlatValue = levelModification();
        withFlatValue.setFlatValue(2);

        assertBadRequest(ops.addEffect(root, 20L, passive.getId(), withFlatValue),
                "flatValue and sourceAbility must be omitted when valueSource is LEVEL");

        ModificationEffectRequestDTO withSourceAbility = levelModification();
        withSourceAbility.setSourceAbility(Ability.STR);

        assertBadRequest(ops.addEffect(root, 20L, passive.getId(), withSourceAbility),
                "flatValue and sourceAbility must be omitted when valueSource is LEVEL");

        when(modificationEffectRepository.save(any(ModificationEffect.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(ops.addEffect(root, 20L, passive.getId(), levelModification())).isNull();
        assertThat(passive.getModificationEffects()).singleElement()
                .satisfies(e -> assertThat(e.getValueSource()).isEqualTo(ValueSource.LEVEL));
    }

    // A3: PB can't be raised by itself -- the value would read the slot it
    // is changing. Other slots may still add PB.
    @Test
    void aProficiencyBonusModificationCantUseProficiencyBonusAsItsValue() {
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        Passive passive = passiveOn(feat);
        ModificationEffectRequestDTO selfReferential = levelModification();
        selfReferential.setAdjustableValue(AdjustableValue.PROFICIENCY_BONUS);
        selfReferential.setValueSource(ValueSource.PROFICIENCY_BONUS);

        assertBadRequest(ops.addEffect(root, 20L, passive.getId(), selfReferential),
                "a PROFICIENCY_BONUS modification can't use PROFICIENCY_BONUS as its value");
        assertThat(passive.getModificationEffects()).isEmpty();

        when(modificationEffectRepository.save(any(ModificationEffect.class))).thenAnswer(inv -> inv.getArgument(0));
        ModificationEffectRequestDTO pbOnInitiative = levelModification();
        pbOnInitiative.setAdjustableValue(AdjustableValue.INITIATIVE);
        pbOnInitiative.setValueSource(ValueSource.PROFICIENCY_BONUS);
        assertThat(ops.addEffect(root, 20L, passive.getId(), pbOnInitiative)).isNull();
    }

    // --- ValueSource.LEVEL on bonus damage rows (DamageRequestDTO passthrough) ---

    @Test
    void levelValueSourceAllowedOnBonusDamage() {
        DamageRequestDTO d = damage();
        d.setValueSource(ValueSource.LEVEL);
        // abilityRef deliberately left unset -- LEVEL doesn't need one,
        // mirroring PROFICIENCY_BONUS's shape on ModificationEffect.

        assertThat(rules.validateActionRequest(attackRequest(d))).isNull();

        Damage built = rules.buildDamages(List.of(d), null).get(0);
        assertThat(built.getValueSource()).isEqualTo(ValueSource.LEVEL);
        assertThat(built.getAbilityRef()).isNull();
    }
}
