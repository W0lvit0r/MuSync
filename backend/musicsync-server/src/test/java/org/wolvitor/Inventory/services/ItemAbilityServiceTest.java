package org.wolvitor.Inventory.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.ConditionEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.ConditionEffectRepository;
import org.wolvitor.Classes.repos.ModificationEffectRepository;
import org.wolvitor.Classes.repos.PassiveRepository;
import org.wolvitor.Classes.repos.SpellEffectRepository;
import org.wolvitor.Classes.services.ActionPassiveRules;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.ConditionEffectRequestDTO;
import org.wolvitor.dtos.Classes.DamageRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.ConditionEffectMode;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.EffectType;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;
import org.wolvitor.enums.TimeUnit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ItemAbilityServiceTest {

    private static final long CAMPAIGN_ID = 1L;
    private static final long DM_ID = 99L;
    private static final long PLAYER_ID = 5L;

    @Mock
    private CampaignRepository campaignRepository;
    @Mock
    private CatalogItemRepository catalogItemRepository;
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

    private ItemAbilityService service() {
        return new ItemAbilityService(campaignRepository, catalogItemRepository, actionRepository, passiveRepository,
                new ActionPassiveRules(actionRepository, modificationEffectRepository, conditionEffectRepository,
                        spellEffectRepository, skillDefinitionRepository, spellRepository, proficiencyEffectRepository));
    }

    private void givenCampaign() {
        User dm = new User(DM_ID, "DM", "dm@example.invalid", null, null, true, null, null);
        User player = new User(PLAYER_ID, "P", "p@example.invalid", null, null, true, null, null);
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(
                new Campaign(CAMPAIGN_ID, "Test Campaign", "code", List.of(dm, player), dm, List.of(), null)));
    }

    private static CatalogItem ring(boolean attunable) {
        CatalogItem ring = new CatalogItem(10L, "Ring of Embers", null, ItemType.MAGIC_ITEMS, Rarity.RARE, 0.1);
        ring.setCampaignId(CAMPAIGN_ID);
        ring.setAttunable(attunable);
        return ring;
    }

    private void givenItem(CatalogItem item) {
        when(catalogItemRepository.findById(item.getId())).thenReturn(Optional.of(item));
    }

    private static Action itemAction(Long id, CatalogItem item, String description) {
        Action action = new Action(id, null, ActionType.ACTION, false, description, null, null, null, null, null,
                new ArrayList<>());
        action.setCatalogItem(item);
        item.getActions().add(action);
        return action;
    }

    private static Passive itemPassive(Long id, CatalogItem item) {
        Passive passive = new Passive(id, null, "Warmth", "Cozy.", new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        passive.setCatalogItem(item);
        item.getPassives().add(passive);
        return passive;
    }

    private static ActionRequestDTO attackRequest() {
        ActionRequestDTO request = new ActionRequestDTO(ActionType.ACTION, true, "Flare", null, Ability.CHA, 30, 1, TimeUnit.ROUNDS,
                List.of(new DamageRequestDTO(DamageDie.D6, 2, null, DamageTypes.FIRE)));
        request.setName("Flare");
        return request;
    }

    private static ConditionEffectRequestDTO conditionRequest() {
        ConditionEffectRequestDTO request = new ConditionEffectRequestDTO();
        request.setEffectType(EffectType.CONDITION);
        request.setCondition(Conditions.values()[0]);
        request.setMode(ConditionEffectMode.IMMUNE);
        return request;
    }

    // --- access ---

    @Test
    void unknownCampaignIs404AndNonDmIs403() {
        when(campaignRepository.findById(2L)).thenReturn(Optional.empty());
        assertThat(service().addAction(2L, DM_ID, 10L, attackRequest()).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        givenCampaign();
        ResponseEntity<?> player = service().addAction(CAMPAIGN_ID, PLAYER_ID, 10L, attackRequest());
        assertThat(player.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(player.getBody()).isEqualTo(Map.of("message", "only the campaign's DM can manage item actions and passives"));
    }

    @Test
    void unknownForeignAndGlobalItemsAreRejected() {
        givenCampaign();
        when(catalogItemRepository.findById(404L)).thenReturn(Optional.empty());
        assertThat(service().addPassive(CAMPAIGN_ID, DM_ID, 404L, new PassiveRequestDTO("A", "B", List.of()))
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        CatalogItem foreign = ring(true);
        foreign.setCampaignId(2L);
        givenItem(foreign);
        assertThat(service().addPassive(CAMPAIGN_ID, DM_ID, 10L, new PassiveRequestDTO("A", "B", List.of()))
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        CatalogItem global = new CatalogItem(11L, "Torch", null, ItemType.GEAR, Rarity.COMMON, 1.0);
        givenItem(global);
        ResponseEntity<?> response = service().addPassive(CAMPAIGN_ID, DM_ID, 11L, new PassiveRequestDTO("A", "B", List.of()));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "global items can't be changed"));
    }

    // --- actions ---

    @Test
    void addActionAttachesItToTheItem() {
        givenCampaign();
        CatalogItem ring = ring(true);
        givenItem(ring);
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> {
            Action action = inv.getArgument(0);
            action.setId(70L);
            return action;
        });
        ActionRequestDTO request = attackRequest();
        request.setRequiresAttunement(true);

        ResponseEntity<?> response = service().addAction(CAMPAIGN_ID, DM_ID, 10L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Action saved = ring.getActions().get(0);
        assertThat(saved.getCatalogItem()).isSameAs(ring);
        assertThat(saved.getFeature()).isNull();
        assertThat(saved.isRequiresAttunement()).isTrue();
        assertThat(saved.getDamages()).hasSize(1);
        CatalogItemDTO body = (CatalogItemDTO) response.getBody();
        assertThat(body.getActions()).singleElement().satisfies(dto -> {
            assertThat(dto.getId()).isEqualTo(70L);
            assertThat(dto.isRequiresAttunement()).isTrue();
        });
    }

    @Test
    void addActionValidatesLikeTheClassRoutes() {
        givenCampaign();
        givenItem(ring(true));
        ActionRequestDTO missingAbility = attackRequest();
        missingAbility.setMainAbility(null);

        ResponseEntity<?> response = service().addAction(CAMPAIGN_ID, DM_ID, 10L, missingAbility);

        assertThat(response.getBody()).isEqualTo(Map.of("message", "mainAbility is required when isAttack is true"));
        verify(actionRepository, never()).save(any());
    }

    @Test
    void attunementOnlyActionsNeedAnAttunableItem() {
        givenCampaign();
        givenItem(ring(false));
        ActionRequestDTO request = attackRequest();
        request.setRequiresAttunement(true);

        ResponseEntity<?> response = service().addAction(CAMPAIGN_ID, DM_ID, 10L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "requiresAttunement is only allowed on attunable items"));
    }

    @Test
    void aSubActionsParentMustBelongToTheSameItem() {
        givenCampaign();
        CatalogItem ring = ring(true);
        givenItem(ring);
        CatalogItem otherItem = ring(true);
        otherItem.setId(12L);
        Action foreignParent = itemAction(80L, otherItem, "Elsewhere");
        when(actionRepository.findById(80L)).thenReturn(Optional.of(foreignParent));
        ActionRequestDTO request = new ActionRequestDTO(ActionType.ACTION, false, "Child", 80L, null, null, null, null, null);
        request.setName("Child");

        ResponseEntity<?> response = service().addAction(CAMPAIGN_ID, DM_ID, 10L, request);

        assertThat(response.getBody()).isEqualTo(Map.of("message", "parentAction must belong to the same item"));
    }

    @Test
    void editActionUpdatesItsFieldsAndAttunementFlag() {
        givenCampaign();
        CatalogItem ring = ring(true);
        Action action = itemAction(70L, ring, "Old");
        givenItem(ring);
        when(actionRepository.save(any(Action.class))).thenAnswer(inv -> inv.getArgument(0));
        ActionRequestDTO request = attackRequest();
        request.setRequiresAttunement(true);

        ResponseEntity<?> response = service().editAction(CAMPAIGN_ID, DM_ID, 10L, 70L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(action.getDescription()).isEqualTo("Flare");
        assertThat(action.isAttack()).isTrue();
        assertThat(action.isRequiresAttunement()).isTrue();
    }

    @Test
    void editOrRemoveOfAnActionOfAnotherItemIs404() {
        givenCampaign();
        givenItem(ring(true));

        assertThat(service().editAction(CAMPAIGN_ID, DM_ID, 10L, 70L, attackRequest()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service().removeAction(CAMPAIGN_ID, DM_ID, 10L, 70L).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void theWeaponAttackCantBeEditedOrRemoved() {
        givenCampaign();
        CatalogItem ring = ring(true);
        Action attack = itemAction(70L, ring, "Ring Punch");
        attack.setWeaponAttack(true);
        givenItem(ring);
        String message = "the weapon attack is generated from the weapon's stats and can't be edited or removed";

        ResponseEntity<?> editResponse = service().editAction(CAMPAIGN_ID, DM_ID, 10L, 70L, attackRequest());
        assertThat(editResponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(editResponse.getBody()).isEqualTo(Map.of("message", message));

        ResponseEntity<?> removeResponse = service().removeAction(CAMPAIGN_ID, DM_ID, 10L, 70L);
        assertThat(removeResponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(removeResponse.getBody()).isEqualTo(Map.of("message", message));

        assertThat(ring.getActions()).containsExactly(attack);
        verify(actionRepository, never()).save(any());
        verify(catalogItemRepository, never()).save(any());
    }

    @Test
    void removeActionDetachesSubActionsFirst() {
        givenCampaign();
        CatalogItem ring = ring(true);
        Action parent = itemAction(70L, ring, "Container");
        Action child = itemAction(71L, ring, "Child");
        child.setParentAction(parent);
        givenItem(ring);

        ResponseEntity<?> response = service().removeAction(CAMPAIGN_ID, DM_ID, 10L, 70L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(ring.getActions()).containsExactly(child);
        assertThat(child.getParentAction()).isNull();
        verify(catalogItemRepository).save(ring);
    }

    // --- passives ---

    @Test
    void addPassiveAttachesItToTheItem() {
        givenCampaign();
        CatalogItem ring = ring(true);
        givenItem(ring);
        when(passiveRepository.save(any(Passive.class))).thenAnswer(inv -> inv.getArgument(0));
        PassiveRequestDTO request = new PassiveRequestDTO("Warmth", "Cozy.", List.of());
        request.setRequiresAttunement(true);

        ResponseEntity<?> response = service().addPassive(CAMPAIGN_ID, DM_ID, 10L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(ring.getPassives()).singleElement().satisfies(passive -> {
            assertThat(passive.getCatalogItem()).isSameAs(ring);
            assertThat(passive.getFeature()).isNull();
            assertThat(passive.isRequiresAttunement()).isTrue();
        });
    }

    @Test
    void passivesAreValidatedAndNeedAnAttunableItemForAttunement() {
        givenCampaign();
        givenItem(ring(false));
        PassiveRequestDTO attuned = new PassiveRequestDTO("Warmth", "Cozy.", List.of());
        attuned.setRequiresAttunement(true);

        assertThat(service().addPassive(CAMPAIGN_ID, DM_ID, 10L, new PassiveRequestDTO("", "Cozy.", List.of())).getBody())
                .isEqualTo(Map.of("message", "name is required"));
        assertThat(service().addPassive(CAMPAIGN_ID, DM_ID, 10L, attuned).getBody())
                .isEqualTo(Map.of("message", "requiresAttunement is only allowed on attunable items"));
    }

    @Test
    void editAndRemovePassive() {
        givenCampaign();
        CatalogItem ring = ring(true);
        Passive passive = itemPassive(40L, ring);
        givenItem(ring);
        when(passiveRepository.save(any(Passive.class))).thenAnswer(inv -> inv.getArgument(0));

        PassiveRequestDTO request = new PassiveRequestDTO("Heat", "Hot.", List.of());
        assertThat(service().editPassive(CAMPAIGN_ID, DM_ID, 10L, 40L, request).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(passive.getName()).isEqualTo("Heat");
        assertThat(passive.isRequiresAttunement()).isFalse();

        assertThat(service().removePassive(CAMPAIGN_ID, DM_ID, 10L, 40L).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(ring.getPassives()).isEmpty();
        verify(catalogItemRepository).save(ring);
    }

    // --- effects ---

    @Test
    void proficiencyEffectsAreRejectedOnItemPassives() {
        givenCampaign();
        CatalogItem ring = ring(true);
        Passive passive = itemPassive(40L, ring);
        givenItem(ring);
        org.wolvitor.dtos.Classes.ProficiencyEffectRequestDTO request = new org.wolvitor.dtos.Classes.ProficiencyEffectRequestDTO();
        request.setEffectType(EffectType.PROFICIENCY);
        request.setCategory(org.wolvitor.enums.ProficiencyCategory.ARMOR);
        request.setValue("HEAVY_ARMOR");

        ResponseEntity<?> response = service().addEffect(CAMPAIGN_ID, DM_ID, 10L, 40L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "proficiency effects are only allowed on feature passives"));
        assertThat(passive.getProficiencyEffects()).isEmpty();
    }

    @Test
    void addEffectToAnItemPassive() {
        givenCampaign();
        CatalogItem ring = ring(true);
        Passive passive = itemPassive(40L, ring);
        givenItem(ring);
        when(conditionEffectRepository.save(any(ConditionEffect.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<?> response = service().addEffect(CAMPAIGN_ID, DM_ID, 10L, 40L, conditionRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(passive.getConditionEffects()).hasSize(1);
        assertThat(((CatalogItemDTO) response.getBody()).getPassives().get(0).getEffects()).hasSize(1);
    }

    @Test
    void editAndRemoveEffectCheckTheEffectTypeFirst() {
        givenCampaign();

        assertThat(service().editEffect(CAMPAIGN_ID, DM_ID, 10L, 40L, "NOPE", 1L, conditionRequest()).getBody())
                .isEqualTo(Map.of("message", "effectType must be one of MODIFICATION, CONDITION, SPELL, PROFICIENCY"));
        assertThat(service().editEffect(CAMPAIGN_ID, DM_ID, 10L, 40L, "SPELL", 1L, conditionRequest()).getBody())
                .isEqualTo(Map.of("message", "effectType in the URL must match effectType in the request body"));
        assertThat(service().removeEffect(CAMPAIGN_ID, DM_ID, 10L, 40L, "NOPE", 1L).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void editAndRemoveAConditionEffect() {
        givenCampaign();
        CatalogItem ring = ring(true);
        Passive passive = itemPassive(40L, ring);
        ConditionEffect effect = new ConditionEffect();
        effect.setId(50L);
        effect.setPassive(passive);
        effect.setCondition(Conditions.values()[0]);
        effect.setMode(ConditionEffectMode.APPLY);
        passive.getConditionEffects().add(effect);
        givenItem(ring);
        when(conditionEffectRepository.save(any(ConditionEffect.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service().editEffect(CAMPAIGN_ID, DM_ID, 10L, 40L, "CONDITION", 50L, conditionRequest())
                .getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(effect.getMode()).isEqualTo(ConditionEffectMode.IMMUNE);

        assertThat(service().removeEffect(CAMPAIGN_ID, DM_ID, 10L, 40L, "CONDITION", 50L).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(passive.getConditionEffects()).isEmpty();
        verify(passiveRepository).save(passive);
    }

    @Test
    void effectsOfAPassiveOfAnotherItemAre404() {
        givenCampaign();
        givenItem(ring(true));

        assertThat(service().addEffect(CAMPAIGN_ID, DM_ID, 10L, 40L, conditionRequest()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }
}
