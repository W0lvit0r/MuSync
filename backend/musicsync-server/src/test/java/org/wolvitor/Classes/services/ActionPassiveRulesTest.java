package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.ConditionEffectRepository;
import org.wolvitor.Classes.repos.ModificationEffectRepository;
import org.wolvitor.Classes.repos.SpellEffectRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.TimeUnit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActionPassiveRulesTest {

    @Mock
    private ActionRepository actionRepository;
    @Mock
    private ModificationEffectRepository modificationEffectRepository;
    @Mock
    private ConditionEffectRepository conditionEffectRepository;
    @Mock
    private SpellEffectRepository spellEffectRepository;
    @Mock
    private SkillDefinitionRepository skillDefinitionRepository;
    @Mock
    private SpellRepository spellRepository;

    @InjectMocks
    private ActionPassiveRules rules;

    private static Action itemOwnedAction(Long id, CatalogItem item) {
        Action action = new Action(id, null, ActionType.ACTION, false, "Glow", null, null, null, null, null,
                new ArrayList<>());
        action.setCatalogItem(item);
        return action;
    }

    @Test
    void aParentOwnedByAnItemIsRejectedForAFeatureWithoutThrowing() {
        CatalogItem ring = new CatalogItem();
        ring.setId(5L);
        when(actionRepository.findById(7L)).thenReturn(Optional.of(itemOwnedAction(7L, ring)));
        Feature feature = new Feature();
        feature.setId(3L);

        Object result = rules.resolveParent(7L, null,
                candidate -> candidate.getFeature() != null && candidate.getFeature().getId().equals(feature.getId()),
                "feature");

        assertThat(result).isInstanceOf(ResponseEntity.class);
        ResponseEntity<?> error = (ResponseEntity<?>) result;
        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(error.getBody()).isEqualTo(Map.of("message", "parentAction must belong to the same feature"));
    }

    @Test
    void theOwnerLabelIsUsedInTheMessage() {
        CatalogItem other = new CatalogItem();
        other.setId(6L);
        when(actionRepository.findById(7L)).thenReturn(Optional.of(itemOwnedAction(7L, other)));

        Object result = rules.resolveParent(7L, null,
                candidate -> candidate.getCatalogItem() != null && candidate.getCatalogItem().getId().equals(5L),
                "item");

        assertThat(((ResponseEntity<?>) result).getBody())
                .isEqualTo(Map.of("message", "parentAction must belong to the same item"));
    }

    @Test
    void aTopLevelParentOfTheSameOwnerIsReturned() {
        CatalogItem ring = new CatalogItem();
        ring.setId(5L);
        Action parent = itemOwnedAction(7L, ring);
        when(actionRepository.findById(7L)).thenReturn(Optional.of(parent));

        Object result = rules.resolveParent(7L, 9L,
                candidate -> candidate.getCatalogItem() != null && candidate.getCatalogItem().getId().equals(5L),
                "item");

        assertThat(result).isSameAs(parent);
    }

    @Test
    void noParentIdMeansNoParent() {
        assertThat(rules.resolveParent(null, null, candidate -> true, "item")).isNull();
    }

    @Test
    void attackModifierIsAnAttackOnlyField() {
        ActionRequestDTO nonAttack = new ActionRequestDTO(ActionType.ACTION, false, "Glow", null, null, null, null, null, null);
        nonAttack.setName("Glow");
        nonAttack.setAttackModifier(1);

        ResponseEntity<?> error = rules.validateActionRequest(nonAttack);

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(error.getBody()).isEqualTo(Map.of("message",
                "attack-only fields (mainAbility, range, duration, damages, attackModifier) must be omitted when isAttack is false"));
    }

    @Test
    void editingAnActionAppliesTheAttackModifierOnlyForAttacks() {
        Action action = new Action(1L, null, ActionType.ACTION, true, "Swing", null, Ability.STR, 5, 1,
                TimeUnit.ROUNDS, new ArrayList<>());
        action.setAttackModifier(2);
        ActionRequestDTO attack = new ActionRequestDTO(ActionType.ACTION, true, "Swing", null, Ability.DEX, 5, 1,
                TimeUnit.ROUNDS, List.of());
        attack.setName("Swing");
        attack.setAttackModifier(3);

        rules.applyActionEdit(action, attack, null);
        assertThat(action.getAttackModifier()).isEqualTo(3);

        ActionRequestDTO nonAttack = new ActionRequestDTO(ActionType.ACTION, false, "Glow", null, null, null, null, null, null);
        nonAttack.setName("Glow");
        rules.applyActionEdit(action, nonAttack, null);
        assertThat(action.getAttackModifier()).isNull();
    }

    @Test
    void anActionRequestWithoutANameIsRejected() {
        ActionRequestDTO request = new ActionRequestDTO(ActionType.ACTION, false, "You fly into a rage.",
                null, null, null, null, null, null);

        ResponseEntity<?> response = rules.validateActionRequest(request);

        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "name is required"));
    }

    @Test
    void aBlankNameIsRejectedJustLikeAMissingOne() {
        ActionRequestDTO request = new ActionRequestDTO(ActionType.ACTION, false, "You fly into a rage.",
                null, null, null, null, null, null);
        request.setName("   ");

        ResponseEntity<?> response = rules.validateActionRequest(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aNameOverTheColumnLimitIsRejected() {
        ActionRequestDTO request = new ActionRequestDTO(ActionType.ACTION, false, "You fly into a rage.",
                null, null, null, null, null, null);
        request.setName("x".repeat(121));

        ResponseEntity<?> response = rules.validateActionRequest(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "name must be at most 120 characters"));
    }

    @Test
    void theLengthCheckAppliesToTheTrimmedName() {
        ActionRequestDTO request = new ActionRequestDTO(ActionType.ACTION, false, "You fly into a rage.",
                null, null, null, null, null, null);
        request.setName("  " + "x".repeat(120) + "  ");

        ResponseEntity<?> response = rules.validateActionRequest(request);

        assertThat(response).isNull();
    }

    @Test
    void applyingAnEditTrimsAndStoresTheName() {
        Action action = new Action(1L, null, ActionType.ACTION, false, "Old", null, null, null, null, null,
                new ArrayList<>());
        ActionRequestDTO request = new ActionRequestDTO(ActionType.BONUS_ACTION, false, "You fly into a rage.",
                null, null, null, null, null, null);
        request.setName("  Rage  ");

        rules.applyActionEdit(action, request, null);

        assertThat(action.getName()).isEqualTo("Rage");
    }
}
