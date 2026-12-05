package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.CharacterSheet.repos.ClassSpellBudgetRepository;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.ProficiencyEffect;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.ConditionEffectRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.ModificationEffectRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.Classes.repos.ProficiencyEffectRepository;
import org.wolvitor.Classes.repos.SpellEffectRepository;
import org.wolvitor.Classes.repos.SubclassRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.Spells.repos.SpellListRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.Classes.ProficiencyEffectRequestDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.EffectType;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

// Derived-sheet-values D10: authoring a PROFICIENCY passive effect through
// the class effect routes (ClassManagementService -> FeatureTreeOperations ->
// ActionPassiveRules). The subclass-owner rule is covered in
// SubclassServiceTest (aFirstClassOnlyProficiencyEffect...).
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProficiencyEffectRulesTest {

    @Mock
    private CharacterClassRepository characterClassRepository;
    @Mock
    private FeatureRepository featureRepository;
    @Mock
    private ActionRepository actionRepository;
    @Mock
    private CampaignRepository campaignRepository;
    @Mock
    private SpellListRepository spellListRepository;
    @Mock
    private PassiveRepository passiveRepository;
    @Mock
    private ModificationEffectRepository modificationEffectRepository;
    @Mock
    private ConditionEffectRepository conditionEffectRepository;
    @Mock
    private SpellEffectRepository spellEffectRepository;
    @Mock
    private ProficiencyEffectRepository proficiencyEffectRepository;
    @Mock
    private SkillDefinitionRepository skillDefinitionRepository;
    @Mock
    private SpellRepository spellRepository;
    @Mock
    private CharacterClassEntryRepository characterClassEntryRepository;
    @Mock
    private ClassSpellBudgetRepository classSpellBudgetRepository;
    @Mock
    private SubclassRepository subclassRepository;

    private ActionPassiveRules rules() {
        return new ActionPassiveRules(actionRepository, modificationEffectRepository, conditionEffectRepository,
                spellEffectRepository, skillDefinitionRepository, spellRepository, proficiencyEffectRepository);
    }

    private ClassManagementService service() {
        ActionPassiveRules rules = rules();
        SubclassCatalog catalog = new SubclassCatalog(subclassRepository, characterClassRepository,
                characterClassEntryRepository);
        return new ClassManagementService(characterClassRepository, featureRepository, actionRepository,
                campaignRepository, spellListRepository, passiveRepository, characterClassEntryRepository,
                classSpellBudgetRepository, rules, new ClassCopier(),
                new FeatureTreeOperations(featureRepository, actionRepository, passiveRepository, rules, catalog, skillDefinitionRepository, characterClassRepository),
                subclassRepository, catalog,
                new org.wolvitor.CharacterSheet.services.ImportAdjustmentService(
                        new org.wolvitor.CharacterSheet.derived.SheetCalculator()),
                // No picks in these unit tests: the guard finds no problem.
                org.mockito.Mockito.mock(PickedPartGuards.class));
    }

    private Passive passive;

    private void givenClassWithPassive() {
        Feature feature = new Feature(20L, null, 1, "Training", null, null, new ArrayList<>(), new ArrayList<>());
        passive = new Passive(30L, feature, "Training", "desc", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>());
        feature.setPassives(new ArrayList<>(List.of(passive)));
        CharacterClass clazz = new CharacterClass(5L, 1L, "Fighter", new ArrayList<>(List.of(feature)));
        feature.setCharacterClass(clazz);
        User owner = new User(99L, "DM", "dm@example.invalid", null, null, true, null, null);
        Campaign campaign = new Campaign(1L, "Test Campaign", "code", Collections.singletonList(owner), owner,
                Collections.emptyList(), null);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign));
        when(characterClassRepository.findById(5L)).thenReturn(Optional.of(clazz));
        when(proficiencyEffectRepository.save(any(ProficiencyEffect.class))).thenAnswer(inv -> {
            ProficiencyEffect e = inv.getArgument(0);
            if (e.getId() == null) {
                e.setId(40L);
            }
            return e;
        });
        when(passiveRepository.save(any(Passive.class))).thenAnswer(inv -> inv.getArgument(0));
        when(skillDefinitionRepository.findById(9L))
                .thenReturn(Optional.of(new SkillDefinition(9L, "Religion", Ability.INT, Set.of())));
        when(skillDefinitionRepository.findById(999999L)).thenReturn(Optional.empty());
    }

    private static ProficiencyEffectRequestDTO request(ProficiencyCategory category, String value) {
        ProficiencyEffectRequestDTO request = new ProficiencyEffectRequestDTO();
        request.setEffectType(EffectType.PROFICIENCY);
        request.setCategory(category);
        request.setValue(value);
        return request;
    }

    private static ProficiencyEffectRequestDTO skillRequest(Long skillId, ProficencyLevel level) {
        ProficiencyEffectRequestDTO request = request(ProficiencyCategory.SKILL, null);
        request.setSkillDefinitionId(skillId);
        request.setLevel(level);
        return request;
    }

    private ResponseEntity<?> add(ProficiencyEffectRequestDTO request) {
        return service().addEffect(1L, 99L, 5L, 20L, 30L, request);
    }

    private void assertBadRequest(ResponseEntity<?> response, String message) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", message));
        assertThat(passive.getProficiencyEffects()).isEmpty();
    }

    @Test
    void anArmorGrantIsStored() {
        givenClassWithPassive();

        ResponseEntity<?> response = add(request(ProficiencyCategory.ARMOR, "HEAVY_ARMOR"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(passive.getProficiencyEffects()).hasSize(1);
        ProficiencyEffect stored = passive.getProficiencyEffects().get(0);
        assertThat(stored.getCategory()).isEqualTo(ProficiencyCategory.ARMOR);
        assertThat(stored.getValue()).isEqualTo("HEAVY_ARMOR");
        assertThat(stored.isFirstClassOnly()).isFalse();
        assertThat(stored.getLevel()).isNull();
        assertThat(stored.getSkillDefinition()).isNull();
    }

    @Test
    void categoryIsRequired() {
        givenClassWithPassive();
        assertBadRequest(add(request(null, "HEAVY_ARMOR")), "category is required");
    }

    @Test
    void anUnknownValueIsRejected() {
        givenClassWithPassive();
        assertBadRequest(add(request(ProficiencyCategory.WEAPON, "LIGHTSABER")),
                "value must be a WEAPON constant");
    }

    @Test
    void aSkillGrantTakesNoValue() {
        givenClassWithPassive();
        ProficiencyEffectRequestDTO request = skillRequest(9L, null);
        request.setValue("X");
        assertBadRequest(add(request), "a SKILL grant takes skillDefinitionId, not value");
    }

    @Test
    void aSkillGrantNeedsASkillId() {
        givenClassWithPassive();
        assertBadRequest(add(skillRequest(null, null)), "skillDefinitionId is required for a SKILL grant");
    }

    @Test
    void anUnknownSkillIsRejected() {
        givenClassWithPassive();
        assertBadRequest(add(skillRequest(999999L, null)), "skillDefinitionId does not exist");
    }

    @Test
    void aSkillGrantDefaultsToFullLevel() {
        givenClassWithPassive();

        ResponseEntity<?> response = add(skillRequest(9L, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ProficiencyEffect stored = passive.getProficiencyEffects().get(0);
        assertThat(stored.getLevel()).isEqualTo(ProficencyLevel.FULL);
        assertThat(stored.getSkillDefinition().getId()).isEqualTo(9L);
        assertThat(stored.getValue()).isNull();
    }

    @Test
    void aSkillGrantCannotBeHalf() {
        givenClassWithPassive();
        assertBadRequest(add(skillRequest(9L, ProficencyLevel.HALF)), "level must be FULL or EXPERTISE");
    }

    @Test
    void levelIsOnlyAllowedOnASkillGrant() {
        givenClassWithPassive();
        ProficiencyEffectRequestDTO request = request(ProficiencyCategory.ARMOR, "LIGHT_ARMOR");
        request.setLevel(ProficencyLevel.FULL);
        assertBadRequest(add(request), "level is only allowed on a SKILL grant");
    }

    @Test
    void firstClassOnlyIsAllowedOnAClassFeature() {
        givenClassWithPassive();
        ProficiencyEffectRequestDTO request = request(ProficiencyCategory.ARMOR, "HEAVY_ARMOR");
        request.setFirstClassOnly(true);

        ResponseEntity<?> response = add(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(passive.getProficiencyEffects().get(0).isFirstClassOnly()).isTrue();
    }

    @Test
    void aLanguageGrantIsAccepted() {
        givenClassWithPassive();

        ResponseEntity<?> response = add(request(ProficiencyCategory.LANGUAGE, "ELVISH"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(passive.getProficiencyEffects().get(0).getValue()).isEqualTo("ELVISH");
    }

    @Test
    void editingWithANullFirstClassOnlyKeepsIt() {
        givenClassWithPassive();
        ProficiencyEffectRequestDTO create = request(ProficiencyCategory.ARMOR, "HEAVY_ARMOR");
        create.setFirstClassOnly(true);
        add(create);
        ProficiencyEffect stored = passive.getProficiencyEffects().get(0);

        ResponseEntity<?> response = service().editEffect(1L, 99L, 5L, 20L, 30L, "PROFICIENCY", stored.getId(),
                request(ProficiencyCategory.ARMOR, "MEDIUM_ARMOR"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(stored.getValue()).isEqualTo("MEDIUM_ARMOR");
        assertThat(stored.isFirstClassOnly()).isTrue();
    }

    @Test
    void removingAGrantEmptiesTheList() {
        givenClassWithPassive();
        add(request(ProficiencyCategory.ARMOR, "HEAVY_ARMOR"));
        Long id = passive.getProficiencyEffects().get(0).getId();

        ResponseEntity<?> response = service().removeEffect(1L, 99L, 5L, 20L, 30L, "PROFICIENCY", id);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(passive.getProficiencyEffects()).isEmpty();
    }

    @Test
    void anUnknownEffectTypeListsProficiency() {
        ResponseEntity<?> response = (ResponseEntity<?>) rules().resolveEffectType("NOPE");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody())
                .isEqualTo(Map.of("message", "effectType must be one of MODIFICATION, CONDITION, SPELL, PROFICIENCY"));
    }

    @Test
    void editingASkillGrantWithANullLevelKeepsItsExpertise() {
        givenClassWithPassive();
        add(skillRequest(9L, ProficencyLevel.EXPERTISE));
        ProficiencyEffect stored = passive.getProficiencyEffects().get(0);

        ResponseEntity<?> response = service().editEffect(1L, 99L, 5L, 20L, 30L, "PROFICIENCY", stored.getId(),
                skillRequest(9L, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(stored.getLevel()).isEqualTo(ProficencyLevel.EXPERTISE);
    }

    @Test
    void editingAnArmorGrantIntoASkillGrantWithANullLevelStoresFull() {
        givenClassWithPassive();
        add(request(ProficiencyCategory.ARMOR, "HEAVY_ARMOR"));
        ProficiencyEffect stored = passive.getProficiencyEffects().get(0);

        ResponseEntity<?> response = service().editEffect(1L, 99L, 5L, 20L, 30L, "PROFICIENCY", stored.getId(),
                skillRequest(9L, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(stored.getCategory()).isEqualTo(ProficiencyCategory.SKILL);
        assertThat(stored.getLevel()).isEqualTo(ProficencyLevel.FULL);
    }
}
