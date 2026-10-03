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
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.ConditionEffectRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.Classes.repos.ModificationEffectRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.Classes.repos.SpellEffectRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.dtos.Classes.SpellEffectDTO;
import org.wolvitor.dtos.Classes.SpellEffectRequestDTO;
import org.wolvitor.enums.EffectType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.SpellAccessType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

// Task 10: ALWAYS_PREPARED / EXPANDED_LIST validation semantics (pin tests).
// These tests verify that both new access types reject maxUses/regainAt/useCost
// with the exact message, and that they store and round-trip via DTO correctly.
@ExtendWith(MockitoExtension.class)
class SpellAccessTypeTest {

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

    private FeatureTreeOperations ops;

    @BeforeEach
    void setUp() {
        ActionPassiveRules rules = new ActionPassiveRules(actionRepository, modificationEffectRepository,
                conditionEffectRepository, spellEffectRepository, skillDefinitionRepository, spellRepository, proficiencyEffectRepository);
        ops = new FeatureTreeOperations(featureRepository, actionRepository, passiveRepository, rules, catalog, skillDefinitionRepository, null);
    }

    private static void assertBadRequest(ResponseEntity<?> response, String message) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", message));
    }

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

    private static Spell globalSpell(long id) {
        Spell spell = new Spell();
        spell.setId(id);
        spell.setCampaignId(null);
        return spell;
    }

    @Test
    void alwaysPreparedRejectsLimitedFields() {
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        passiveOn(feat);
        when(spellRepository.findById(7L)).thenReturn(Optional.of(globalSpell(7L)));

        SpellEffectRequestDTO request = new SpellEffectRequestDTO();
        request.setEffectType(EffectType.SPELL);
        request.setSpellId(7L);
        request.setAccessType(SpellAccessType.ALWAYS_PREPARED);
        request.setMaxUses(1);

        assertBadRequest(ops.addEffect(root, 20L, 40L, request),
                "maxUses, regainAt and useCost must be omitted when accessType is ALWAYS_PREPARED");
    }

    @Test
    void expandedListRejectsLimitedFields() {
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        passiveOn(feat);
        when(spellRepository.findById(7L)).thenReturn(Optional.of(globalSpell(7L)));

        SpellEffectRequestDTO request = new SpellEffectRequestDTO();
        request.setEffectType(EffectType.SPELL);
        request.setSpellId(7L);
        request.setAccessType(SpellAccessType.EXPANDED_LIST);
        request.setRegainAt(org.wolvitor.enums.RegainAt.LONG_REST);

        assertBadRequest(ops.addEffect(root, 20L, 40L, request),
                "maxUses, regainAt and useCost must be omitted when accessType is EXPANDED_LIST");
    }

    @Test
    void bothNewTypesStoreAndReadBack() {
        CharacterClass root = homebrewClass();
        Feature feat = feature(20L, root);
        Passive passive = passiveOn(feat);
        when(spellRepository.findById(7L)).thenReturn(Optional.of(globalSpell(7L)));
        when(spellEffectRepository.save(any(SpellEffect.class))).thenAnswer(inv -> inv.getArgument(0));

        // Test ALWAYS_PREPARED
        SpellEffectRequestDTO alwaysPreparedRequest = new SpellEffectRequestDTO();
        alwaysPreparedRequest.setEffectType(EffectType.SPELL);
        alwaysPreparedRequest.setSpellId(7L);
        alwaysPreparedRequest.setAccessType(SpellAccessType.ALWAYS_PREPARED);

        assertThat(ops.addEffect(root, 20L, 40L, alwaysPreparedRequest)).isNull();

        assertThat(passive.getSpellEffects()).singleElement()
                .satisfies(e -> {
                    assertThat(e.getAccessType()).isEqualTo(SpellAccessType.ALWAYS_PREPARED);
                    assertThat(e.getMaxUses()).isNull();
                    assertThat(e.getRegainAt()).isNull();
                    assertThat(e.getUseCost()).isEqualTo(1);
                });

        // Verify DTO round-trip via AbilityDtoMapper
        SpellEffectDTO dto = AbilityDtoMapper.toDto(passive.getSpellEffects().get(0));
        assertThat(dto.getAccessType()).isEqualTo(SpellAccessType.ALWAYS_PREPARED);
        assertThat(dto.getMaxUses()).isNull();
        assertThat(dto.getRegainAt()).isNull();
        assertThat(dto.getUseCost()).isEqualTo(1);

        // Clear and test EXPANDED_LIST
        passive.getSpellEffects().clear();
        SpellEffectRequestDTO expandedListRequest = new SpellEffectRequestDTO();
        expandedListRequest.setEffectType(EffectType.SPELL);
        expandedListRequest.setSpellId(7L);
        expandedListRequest.setAccessType(SpellAccessType.EXPANDED_LIST);

        assertThat(ops.addEffect(root, 20L, 40L, expandedListRequest)).isNull();

        assertThat(passive.getSpellEffects()).singleElement()
                .satisfies(e -> {
                    assertThat(e.getAccessType()).isEqualTo(SpellAccessType.EXPANDED_LIST);
                    assertThat(e.getMaxUses()).isNull();
                    assertThat(e.getRegainAt()).isNull();
                    assertThat(e.getUseCost()).isEqualTo(1);
                });

        // Verify DTO round-trip via AbilityDtoMapper
        SpellEffectDTO expandedDto = AbilityDtoMapper.toDto(passive.getSpellEffects().get(0));
        assertThat(expandedDto.getAccessType()).isEqualTo(SpellAccessType.EXPANDED_LIST);
        assertThat(expandedDto.getMaxUses()).isNull();
        assertThat(expandedDto.getRegainAt()).isNull();
        assertThat(expandedDto.getUseCost()).isEqualTo(1);
    }
}
