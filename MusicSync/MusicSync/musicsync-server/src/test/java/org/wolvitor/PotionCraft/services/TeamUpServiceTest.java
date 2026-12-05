package org.wolvitor.PotionCraft.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.PotionCraft.entities.PlayerRecipeProgress;
import org.wolvitor.PotionCraft.entities.Recipe;
import org.wolvitor.PotionCraft.entities.RecipeIngredient;
import org.wolvitor.PotionCraft.entities.TeamUpParticipant;
import org.wolvitor.PotionCraft.entities.TeamUpSession;
import org.wolvitor.PotionCraft.repos.PlayerRecipeProgressRepository;
import org.wolvitor.PotionCraft.repos.RecipeRepository;
import org.wolvitor.PotionCraft.repos.TeamUpParticipantRepository;
import org.wolvitor.PotionCraft.repos.TeamUpSessionRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.PotionCraft.InitiateTeamUpRequestDTO;
import org.wolvitor.dtos.PotionCraft.TeamUpParticipantRollDTO;
import org.wolvitor.dtos.PotionCraft.TeamUpRollRequestDTO;
import org.wolvitor.dtos.PotionCraft.TeamUpRollResponseDTO;
import org.wolvitor.dtos.PotionCraft.TeamUpSessionDTO;
import org.wolvitor.enums.BrewOutcome;
import org.wolvitor.enums.DieType;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;
import org.wolvitor.enums.TeamUpMode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TeamUpServiceTest {

    @Mock private TeamUpSessionRepository teamUpSessionRepository;
    @Mock private TeamUpParticipantRepository teamUpParticipantRepository;
    @Mock private RecipeRepository recipeRepository;
    @Mock private PlayerRecipeProgressRepository playerRecipeProgressRepository;
    @Mock private InventoryItemRepository inventoryItemRepository;
    @Mock private CampaignRepository campaignRepository;
    @Mock private DiceRoller diceRoller;
    @Mock private TeamUpDtoAssembler teamUpDtoAssembler;
    @Mock private TeamUpBroadcaster teamUpBroadcaster;

    @InjectMocks
    private TeamUpService teamUpService;

    private static final Long CAMPAIGN_ID = 1L;
    private static final Long DM_ID = 99L;
    private static final Long RECIPE_ID = 10L;

    private Campaign campaign() {
        User owner = new User(DM_ID, "DM", "dm@example.invalid", null, null, true, null, null);
        return new Campaign(CAMPAIGN_ID, "Test Campaign", "code", Collections.singletonList(owner), owner, Collections.emptyList(), null);
    }

    private CatalogItem herb() {
        return new CatalogItem(50L, "Sunpetal Herb", null, ItemType.INGREDIENTS, Rarity.COMMON, 0.1);
    }

    private CatalogItem potion() {
        return new CatalogItem(60L, "Minor Healing Potion", null, ItemType.MAGIC_ITEMS, Rarity.COMMON, 0.5);
    }

    private Recipe recipeWithIngredient(int hours, int dc, int requiredQty) {
        Recipe recipe = new Recipe(RECIPE_ID, "Minor Healing Potion", campaign(), potion(), hours, dc, new ArrayList<>());
        recipe.getIngredients().add(new RecipeIngredient(null, recipe, herb(), requiredQty));
        return recipe;
    }

    private void stubDtoAssemblerPassthrough() {
        when(teamUpDtoAssembler.toDto(any(TeamUpSession.class)))
                .thenAnswer(i -> new TeamUpSessionDTO(((TeamUpSession) i.getArgument(0)).getId(), CAMPAIGN_ID, RECIPE_ID, ((TeamUpSession) i.getArgument(0)).getMode(), 0, 0, List.of(), true));
    }

    // --- initiate ---

    @Test
    void initiateLearningSessionNeedsNoIngredientsAndCreatesParticipants() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));
        when(recipeRepository.findById(RECIPE_ID)).thenReturn(Optional.of(recipeWithIngredient(4, 10, 2)));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(eq(CAMPAIGN_ID), anyLong(), eq(RECIPE_ID)))
                .thenReturn(Optional.empty()); // nobody has progress yet -> learned=false for everyone
        when(teamUpParticipantRepository.findByCampaignIdAndUserId(eq(CAMPAIGN_ID), anyLong())).thenReturn(Optional.empty());
        when(teamUpSessionRepository.save(any(TeamUpSession.class))).thenAnswer(i -> {
            TeamUpSession s = i.getArgument(0);
            s.setId(500L);
            return s;
        });
        stubDtoAssemblerPassthrough();

        ResponseEntity<?> response = teamUpService.initiate(CAMPAIGN_ID, DM_ID, new InitiateTeamUpRequestDTO(RECIPE_ID, List.of(5L, 6L)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ArgumentCaptor<TeamUpSession> sessionCaptor = ArgumentCaptor.forClass(TeamUpSession.class);
        verify(teamUpSessionRepository).save(sessionCaptor.capture());
        assertThat(sessionCaptor.getValue().getMode()).isEqualTo(TeamUpMode.LEARNING);
        verify(teamUpParticipantRepository, times(2)).save(any(TeamUpParticipant.class));
        verifyNoInteractions(inventoryItemRepository);
        verify(teamUpBroadcaster).broadcast(eq(CAMPAIGN_ID), any(TeamUpSessionDTO.class));
    }

    @Test
    void initiateBrewingSessionDeductsIngredientsFromPartyInventory() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));
        when(recipeRepository.findById(RECIPE_ID)).thenReturn(Optional.of(recipeWithIngredient(4, 10, 2)));
        PlayerRecipeProgress learnedProgress = new PlayerRecipeProgress(null, CAMPAIGN_ID, 0L, RECIPE_ID, 100, true);
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(eq(CAMPAIGN_ID), anyLong(), eq(RECIPE_ID)))
                .thenReturn(Optional.of(learnedProgress));
        when(teamUpParticipantRepository.findByCampaignIdAndUserId(eq(CAMPAIGN_ID), anyLong())).thenReturn(Optional.empty());
        InventoryItem partyHolding = new InventoryItem(900L, CAMPAIGN_ID, InventoryItem.PARTY_USER_ID, herb(), 5);
        when(inventoryItemRepository.findFirstByCampaignIdAndUserIdAndCharacterIdIsNullAndCatalogItem_IdAndStackableTrue(CAMPAIGN_ID, InventoryItem.PARTY_USER_ID, 50L))
                .thenReturn(Optional.of(partyHolding));
        when(teamUpSessionRepository.save(any(TeamUpSession.class))).thenAnswer(i -> {
            TeamUpSession s = i.getArgument(0);
            s.setId(500L);
            return s;
        });
        stubDtoAssemblerPassthrough();

        ResponseEntity<?> response = teamUpService.initiate(CAMPAIGN_ID, DM_ID, new InitiateTeamUpRequestDTO(RECIPE_ID, List.of(5L, 6L)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ArgumentCaptor<InventoryItem> holdingCaptor = ArgumentCaptor.forClass(InventoryItem.class);
        verify(inventoryItemRepository).save(holdingCaptor.capture());
        assertThat(holdingCaptor.getValue().getQuantity()).isEqualTo(3);
    }

    @Test
    void initiateByNonDmIsForbidden() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));

        ResponseEntity<?> response = teamUpService.initiate(CAMPAIGN_ID, 5L, new InitiateTeamUpRequestDTO(RECIPE_ID, List.of(5L, 6L)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void initiateWithFewerThanTwoParticipantsIsBadRequest() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));

        ResponseEntity<?> response = teamUpService.initiate(CAMPAIGN_ID, DM_ID, new InitiateTeamUpRequestDTO(RECIPE_ID, List.of(5L)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void initiateWithMoreThanFourParticipantsIsBadRequest() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));

        ResponseEntity<?> response = teamUpService.initiate(CAMPAIGN_ID, DM_ID, new InitiateTeamUpRequestDTO(RECIPE_ID, List.of(1L, 2L, 3L, 4L, 5L)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void initiateWithNoRecipeSelectedIsBadRequest() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));

        ResponseEntity<?> response = teamUpService.initiate(CAMPAIGN_ID, DM_ID, new InitiateTeamUpRequestDTO(null, List.of(5L, 6L)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void initiateWithMismatchedLearnedStatusIsConflict() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));
        when(recipeRepository.findById(RECIPE_ID)).thenReturn(Optional.of(recipeWithIngredient(4, 10, 2)));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(CAMPAIGN_ID, 5L, RECIPE_ID))
                .thenReturn(Optional.of(new PlayerRecipeProgress(null, CAMPAIGN_ID, 5L, RECIPE_ID, 100, true)));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(CAMPAIGN_ID, 6L, RECIPE_ID))
                .thenReturn(Optional.empty());
        when(teamUpParticipantRepository.findByCampaignIdAndUserId(eq(CAMPAIGN_ID), anyLong())).thenReturn(Optional.empty());

        ResponseEntity<?> response = teamUpService.initiate(CAMPAIGN_ID, DM_ID, new InitiateTeamUpRequestDTO(RECIPE_ID, List.of(5L, 6L)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void initiateBrewingWithInsufficientPartyIngredientsIsConflict() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));
        when(recipeRepository.findById(RECIPE_ID)).thenReturn(Optional.of(recipeWithIngredient(4, 10, 2)));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(eq(CAMPAIGN_ID), anyLong(), eq(RECIPE_ID)))
                .thenReturn(Optional.of(new PlayerRecipeProgress(null, CAMPAIGN_ID, 0L, RECIPE_ID, 100, true)));
        when(teamUpParticipantRepository.findByCampaignIdAndUserId(eq(CAMPAIGN_ID), anyLong())).thenReturn(Optional.empty());
        when(inventoryItemRepository.findFirstByCampaignIdAndUserIdAndCharacterIdIsNullAndCatalogItem_IdAndStackableTrue(CAMPAIGN_ID, InventoryItem.PARTY_USER_ID, 50L))
                .thenReturn(Optional.empty());

        ResponseEntity<?> response = teamUpService.initiate(CAMPAIGN_ID, DM_ID, new InitiateTeamUpRequestDTO(RECIPE_ID, List.of(5L, 6L)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void initiateWithAParticipantAlreadyInATeamUpIsConflict() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));
        when(recipeRepository.findById(RECIPE_ID)).thenReturn(Optional.of(recipeWithIngredient(4, 10, 2)));
        when(teamUpParticipantRepository.findByCampaignIdAndUserId(CAMPAIGN_ID, 5L))
                .thenReturn(Optional.of(new TeamUpParticipant(1L, 999L, CAMPAIGN_ID, 5L, null)));

        ResponseEntity<?> response = teamUpService.initiate(CAMPAIGN_ID, DM_ID, new InitiateTeamUpRequestDTO(RECIPE_ID, List.of(5L, 6L)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    // --- roll: LEARNING mode ---

    @Test
    void rollInLearningModeAddsHighestToEachParticipantAndKeepsUnfinishedOnesInSession() {
        TeamUpSession session = new TeamUpSession(500L, CAMPAIGN_ID, RECIPE_ID, TeamUpMode.LEARNING, 0, null);
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));
        when(teamUpSessionRepository.findByIdAndCampaignId(500L, CAMPAIGN_ID)).thenReturn(Optional.of(session));
        List<TeamUpParticipant> participants = List.of(
                new TeamUpParticipant(1L, 500L, CAMPAIGN_ID, 5L, null),
                new TeamUpParticipant(2L, 500L, CAMPAIGN_ID, 6L, null));
        when(teamUpParticipantRepository.findByTeamUpSessionId(500L)).thenReturn(participants);
        when(recipeRepository.findById(RECIPE_ID)).thenReturn(Optional.of(recipeWithIngredient(4, 100, 2)));
        when(diceRoller.roll(DieType.D6)).thenReturn(4);
        when(diceRoller.roll(DieType.D8)).thenReturn(2);
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(CAMPAIGN_ID, 5L, RECIPE_ID))
                .thenReturn(Optional.of(new PlayerRecipeProgress(null, CAMPAIGN_ID, 5L, RECIPE_ID, 0, false)));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(CAMPAIGN_ID, 6L, RECIPE_ID))
                .thenReturn(Optional.of(new PlayerRecipeProgress(null, CAMPAIGN_ID, 6L, RECIPE_ID, 0, false)));
        stubDtoAssemblerPassthrough();

        TeamUpRollRequestDTO request = new TeamUpRollRequestDTO(List.of(
                new TeamUpParticipantRollDTO(5L, DieType.D6, 3), // total 7
                new TeamUpParticipantRollDTO(6L, DieType.D8, 1)  // total 3
        ));

        ResponseEntity<?> response = teamUpService.roll(CAMPAIGN_ID, 500L, DM_ID, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        TeamUpRollResponseDTO body = (TeamUpRollResponseDTO) response.getBody();
        assertThat(body.getHighest()).isEqualTo(7);
        assertThat(body.getFinishedUserIds()).isEmpty();

        ArgumentCaptor<PlayerRecipeProgress> progressCaptor = ArgumentCaptor.forClass(PlayerRecipeProgress.class);
        verify(playerRecipeProgressRepository, times(2)).save(progressCaptor.capture());
        assertThat(progressCaptor.getAllValues()).allSatisfy(p -> assertThat(p.getLearnedAmount()).isEqualTo(7));
        verify(teamUpSessionRepository, never()).delete(any());
    }

    @Test
    void rollInLearningModeRemovesAParticipantWhoReachesTheDc() {
        TeamUpSession session = new TeamUpSession(500L, CAMPAIGN_ID, RECIPE_ID, TeamUpMode.LEARNING, 0, null);
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));
        when(teamUpSessionRepository.findByIdAndCampaignId(500L, CAMPAIGN_ID)).thenReturn(Optional.of(session));
        List<TeamUpParticipant> participants = List.of(new TeamUpParticipant(1L, 500L, CAMPAIGN_ID, 5L, null));
        when(teamUpParticipantRepository.findByTeamUpSessionId(500L)).thenReturn(participants);
        when(recipeRepository.findById(RECIPE_ID)).thenReturn(Optional.of(recipeWithIngredient(4, 10, 2)));
        when(diceRoller.roll(DieType.D6)).thenReturn(6);
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(CAMPAIGN_ID, 5L, RECIPE_ID))
                .thenReturn(Optional.of(new PlayerRecipeProgress(null, CAMPAIGN_ID, 5L, RECIPE_ID, 5, false)));
        when(teamUpParticipantRepository.findByTeamUpSessionIdAndUserId(500L, 5L)).thenReturn(Optional.of(participants.get(0)));
        stubDtoAssemblerPassthrough();

        TeamUpRollRequestDTO request = new TeamUpRollRequestDTO(List.of(new TeamUpParticipantRollDTO(5L, DieType.D6, 3))); // total 9, 5+9=14 >= dc 10

        ResponseEntity<?> response = teamUpService.roll(CAMPAIGN_ID, 500L, DM_ID, request);

        TeamUpRollResponseDTO body = (TeamUpRollResponseDTO) response.getBody();
        assertThat(body.getFinishedUserIds()).containsExactly(5L);
        verify(teamUpParticipantRepository).delete(participants.get(0));
        // last participant finished -> whole session closes
        verify(teamUpSessionRepository).delete(session);
    }

    @Test
    void rollWithRollsNotMatchingParticipantsIsBadRequest() {
        TeamUpSession session = new TeamUpSession(500L, CAMPAIGN_ID, RECIPE_ID, TeamUpMode.LEARNING, 0, null);
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));
        when(teamUpSessionRepository.findByIdAndCampaignId(500L, CAMPAIGN_ID)).thenReturn(Optional.of(session));
        when(teamUpParticipantRepository.findByTeamUpSessionId(500L))
                .thenReturn(List.of(new TeamUpParticipant(1L, 500L, CAMPAIGN_ID, 5L, null)));

        TeamUpRollRequestDTO request = new TeamUpRollRequestDTO(List.of(new TeamUpParticipantRollDTO(6L, DieType.D6, 1)));

        ResponseEntity<?> response = teamUpService.roll(CAMPAIGN_ID, 500L, DM_ID, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rollByNonDmIsForbidden() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));

        ResponseEntity<?> response = teamUpService.roll(CAMPAIGN_ID, 500L, 5L, new TeamUpRollRequestDTO(List.of()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    // --- roll: BREWING mode ---

    @Test
    void rollInBrewingModeAddsHighestToSharedProgress() {
        TeamUpSession session = new TeamUpSession(500L, CAMPAIGN_ID, RECIPE_ID, TeamUpMode.BREWING, 0, 0);
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));
        when(teamUpSessionRepository.findByIdAndCampaignId(500L, CAMPAIGN_ID)).thenReturn(Optional.of(session));
        when(teamUpParticipantRepository.findByTeamUpSessionId(500L))
                .thenReturn(List.of(new TeamUpParticipant(1L, 500L, CAMPAIGN_ID, 5L, null)));
        when(recipeRepository.findById(RECIPE_ID)).thenReturn(Optional.of(recipeWithIngredient(4, 100, 2)));
        when(diceRoller.roll(DieType.D6)).thenReturn(4);
        stubDtoAssemblerPassthrough();

        TeamUpRollRequestDTO request = new TeamUpRollRequestDTO(List.of(new TeamUpParticipantRollDTO(5L, DieType.D6, 2))); // total 6

        ResponseEntity<?> response = teamUpService.roll(CAMPAIGN_ID, 500L, DM_ID, request);

        TeamUpRollResponseDTO body = (TeamUpRollResponseDTO) response.getBody();
        assertThat(body.getOutcome()).isEqualTo(BrewOutcome.IN_PROGRESS);
        assertThat(body.getBrewingProgress()).isEqualTo(6);
        assertThat(body.getInvestedHours()).isEqualTo(1);
        verify(teamUpSessionRepository).save(session);
        assertThat(session.getBrewingProgress()).isEqualTo(6);
    }

    @Test
    void rollInBrewingModeSucceedingAddsPotionToPartyInventoryAndClosesSession() {
        TeamUpSession session = new TeamUpSession(500L, CAMPAIGN_ID, RECIPE_ID, TeamUpMode.BREWING, 0, 8);
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));
        when(teamUpSessionRepository.findByIdAndCampaignId(500L, CAMPAIGN_ID)).thenReturn(Optional.of(session));
        List<TeamUpParticipant> participants = List.of(new TeamUpParticipant(1L, 500L, CAMPAIGN_ID, 5L, null));
        when(teamUpParticipantRepository.findByTeamUpSessionId(500L)).thenReturn(participants);
        when(recipeRepository.findById(RECIPE_ID)).thenReturn(Optional.of(recipeWithIngredient(4, 10, 2)));
        when(diceRoller.roll(DieType.D6)).thenReturn(4);
        when(inventoryItemRepository.findFirstByCampaignIdAndUserIdAndCharacterIdIsNullAndCatalogItem_IdAndStackableTrue(CAMPAIGN_ID, InventoryItem.PARTY_USER_ID, 60L))
                .thenReturn(Optional.empty());
        stubDtoAssemblerPassthrough();

        TeamUpRollRequestDTO request = new TeamUpRollRequestDTO(List.of(new TeamUpParticipantRollDTO(5L, DieType.D6, 2))); // total 6, 8+6=14 > dc 10

        ResponseEntity<?> response = teamUpService.roll(CAMPAIGN_ID, 500L, DM_ID, request);

        TeamUpRollResponseDTO body = (TeamUpRollResponseDTO) response.getBody();
        assertThat(body.getOutcome()).isEqualTo(BrewOutcome.SUCCESS);
        assertThat(body.getResultItem().getName()).isEqualTo("Minor Healing Potion");
        ArgumentCaptor<InventoryItem> holdingCaptor = ArgumentCaptor.forClass(InventoryItem.class);
        verify(inventoryItemRepository).save(holdingCaptor.capture());
        assertThat(holdingCaptor.getValue().getCatalogItem().getName()).isEqualTo("Minor Healing Potion");
        assertThat(holdingCaptor.getValue().getQuantity()).isEqualTo(1);
        verify(teamUpParticipantRepository).deleteAll(participants);
        verify(teamUpSessionRepository).delete(session);
    }

    @Test
    void rollInBrewingModeRunningOutOfHoursFailsWithoutRefund() {
        TeamUpSession session = new TeamUpSession(500L, CAMPAIGN_ID, RECIPE_ID, TeamUpMode.BREWING, 3, 2);
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));
        when(teamUpSessionRepository.findByIdAndCampaignId(500L, CAMPAIGN_ID)).thenReturn(Optional.of(session));
        List<TeamUpParticipant> participants = List.of(new TeamUpParticipant(1L, 500L, CAMPAIGN_ID, 5L, null));
        when(teamUpParticipantRepository.findByTeamUpSessionId(500L)).thenReturn(participants);
        when(recipeRepository.findById(RECIPE_ID)).thenReturn(Optional.of(recipeWithIngredient(4, 100, 2)));
        when(diceRoller.roll(DieType.D6)).thenReturn(1);
        stubDtoAssemblerPassthrough();

        TeamUpRollRequestDTO request = new TeamUpRollRequestDTO(List.of(new TeamUpParticipantRollDTO(5L, DieType.D6, 0))); // total 1, hours 3+1=4 >= 4

        ResponseEntity<?> response = teamUpService.roll(CAMPAIGN_ID, 500L, DM_ID, request);

        TeamUpRollResponseDTO body = (TeamUpRollResponseDTO) response.getBody();
        assertThat(body.getOutcome()).isEqualTo(BrewOutcome.FAILED);
        verifyNoInteractions(inventoryItemRepository);
        verify(teamUpSessionRepository).delete(session);
    }

    // --- abort ---

    @Test
    void abortInBrewingModeRefundsIngredientsToPartyInventoryInFull() {
        TeamUpSession session = new TeamUpSession(500L, CAMPAIGN_ID, RECIPE_ID, TeamUpMode.BREWING, 3, 8);
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));
        when(teamUpSessionRepository.findByIdAndCampaignId(500L, CAMPAIGN_ID)).thenReturn(Optional.of(session));
        when(recipeRepository.findById(RECIPE_ID)).thenReturn(Optional.of(recipeWithIngredient(4, 100, 2)));
        List<TeamUpParticipant> participants = List.of(new TeamUpParticipant(1L, 500L, CAMPAIGN_ID, 5L, 4));
        when(teamUpParticipantRepository.findByTeamUpSessionId(500L)).thenReturn(participants);
        when(inventoryItemRepository.findFirstByCampaignIdAndUserIdAndCharacterIdIsNullAndCatalogItem_IdAndStackableTrue(CAMPAIGN_ID, InventoryItem.PARTY_USER_ID, 50L))
                .thenReturn(Optional.empty());
        stubDtoAssemblerPassthrough();

        ResponseEntity<?> response = teamUpService.abort(CAMPAIGN_ID, 500L, DM_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        ArgumentCaptor<InventoryItem> holdingCaptor = ArgumentCaptor.forClass(InventoryItem.class);
        verify(inventoryItemRepository).save(holdingCaptor.capture());
        assertThat(holdingCaptor.getValue().getQuantity()).isEqualTo(2);
        verify(teamUpSessionRepository).delete(session);
    }

    @Test
    void abortInLearningModeDoesNotTouchInventory() {
        TeamUpSession session = new TeamUpSession(500L, CAMPAIGN_ID, RECIPE_ID, TeamUpMode.LEARNING, 0, null);
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));
        when(teamUpSessionRepository.findByIdAndCampaignId(500L, CAMPAIGN_ID)).thenReturn(Optional.of(session));
        when(teamUpParticipantRepository.findByTeamUpSessionId(500L))
                .thenReturn(List.of(new TeamUpParticipant(1L, 500L, CAMPAIGN_ID, 5L, null)));
        stubDtoAssemblerPassthrough();

        ResponseEntity<?> response = teamUpService.abort(CAMPAIGN_ID, 500L, DM_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verifyNoInteractions(inventoryItemRepository);
        verify(teamUpSessionRepository).delete(session);
    }

    @Test
    void abortByNonDmIsForbidden() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));

        ResponseEntity<?> response = teamUpService.abort(CAMPAIGN_ID, 500L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void abortUnknownSessionIs404() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaign()));
        when(teamUpSessionRepository.findByIdAndCampaignId(500L, CAMPAIGN_ID)).thenReturn(Optional.empty());

        ResponseEntity<?> response = teamUpService.abort(CAMPAIGN_ID, 500L, DM_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
