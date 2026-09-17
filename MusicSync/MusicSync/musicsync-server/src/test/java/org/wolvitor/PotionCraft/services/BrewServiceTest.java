package org.wolvitor.PotionCraft.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.PotionCraft.entities.BrewSession;
import org.wolvitor.PotionCraft.entities.PlayerIngredientHolding;
import org.wolvitor.PotionCraft.entities.PlayerRecipeProgress;
import org.wolvitor.PotionCraft.entities.Recipe;
import org.wolvitor.PotionCraft.entities.RecipeIngredient;
import org.wolvitor.PotionCraft.repos.BrewSessionRepository;
import org.wolvitor.PotionCraft.repos.PlayerIngredientHoldingRepository;
import org.wolvitor.PotionCraft.repos.PlayerRecipeProgressRepository;
import org.wolvitor.PotionCraft.repos.RecipeRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.dtos.PotionCraft.BrewRollRequestDTO;
import org.wolvitor.dtos.PotionCraft.BrewRollResponseDTO;
import org.wolvitor.dtos.PotionCraft.BrewStartResponseDTO;
import org.wolvitor.enums.BrewOutcome;
import org.wolvitor.enums.DieType;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BrewServiceTest {

    @Mock private RecipeRepository recipeRepository;
    @Mock private PlayerRecipeProgressRepository playerRecipeProgressRepository;
    @Mock private PlayerIngredientHoldingRepository playerIngredientHoldingRepository;
    @Mock private BrewSessionRepository brewSessionRepository;
    @Mock private DiceRoller diceRoller;

    @InjectMocks
    private BrewService brewService;

    private Campaign campaign(Long id) {
        return new Campaign(id, "Test Campaign", "CODE", new ArrayList<>(), null, new ArrayList<>(), null);
    }

    private CatalogItem herb(Long id) {
        return new CatalogItem(id, "Sunpetal Herb", null, ItemType.INGREDIENTS, Rarity.COMMON, 0.1);
    }

    private CatalogItem resultItem(Long id) {
        return new CatalogItem(id, "Minor Healing Potion", null, ItemType.MAGIC_ITEMS, Rarity.COMMON, 0.5);
    }

    private Recipe recipeWithOneIngredient(Long recipeId, Long campaignId, int hours, int dc, Long herbId, int requiredQty) {
        Recipe recipe = new Recipe(recipeId, "Minor Healing Potion", campaign(campaignId), resultItem(100L), hours, dc, new ArrayList<>());
        recipe.getIngredients().add(new RecipeIngredient(null, recipe, herb(herbId), requiredQty));
        return recipe;
    }

    private Recipe recipeWithTwoIngredients(Long recipeId, Long campaignId, int hours, int dc,
                                              Long herbId, int herbQty, Long sulfurId, int sulfurQty) {
        Recipe recipe = new Recipe(recipeId, "Fire Bomb", campaign(campaignId), resultItem(200L), hours, dc, new ArrayList<>());
        recipe.getIngredients().add(new RecipeIngredient(null, recipe, herb(herbId), herbQty));
        recipe.getIngredients().add(new RecipeIngredient(null, recipe, herb(sulfurId), sulfurQty));
        return recipe;
    }

    // --- start() ---

    @Test
    void startReturnsNotFoundWhenRecipeMissing() {
        when(recipeRepository.findById(10L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = brewService.start(5L, 10L, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void startReturnsConflictWhenNotLearned() {
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipeWithOneIngredient(10L, 5L, 4, 15, 20L, 2)));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(5L, 1L, 10L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = brewService.start(5L, 10L, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void startReturnsConflictWhenIngredientsInsufficient() {
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipeWithOneIngredient(10L, 5L, 4, 15, 20L, 3)));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(5L, 1L, 10L))
                .thenReturn(Optional.of(new PlayerRecipeProgress(1L, 5L, 1L, 10L, 20, true)));
        when(brewSessionRepository.findByCampaignIdAndUserIdAndRecipeId(5L, 1L, 10L)).thenReturn(Optional.empty());
        when(playerIngredientHoldingRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(5L, 1L, 20L))
                .thenReturn(Optional.of(new PlayerIngredientHolding(1L, 5L, 1L, herb(20L), 2)));

        ResponseEntity<?> response = brewService.start(5L, 10L, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(playerIngredientHoldingRepository, never()).save(any());
    }

    @Test
    void startReturnsConflictWhenSessionAlreadyExists() {
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipeWithOneIngredient(10L, 5L, 4, 15, 20L, 2)));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(5L, 1L, 10L))
                .thenReturn(Optional.of(new PlayerRecipeProgress(1L, 5L, 1L, 10L, 20, true)));
        when(brewSessionRepository.findByCampaignIdAndUserIdAndRecipeId(5L, 1L, 10L))
                .thenReturn(Optional.of(new BrewSession(1L, 5L, 1L, 10L, 0, 0)));

        ResponseEntity<?> response = brewService.start(5L, 10L, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void startDeductsIngredientsAndCreatesSessionOnSuccess() {
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipeWithOneIngredient(10L, 5L, 4, 15, 20L, 2)));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(5L, 1L, 10L))
                .thenReturn(Optional.of(new PlayerRecipeProgress(1L, 5L, 1L, 10L, 20, true)));
        when(brewSessionRepository.findByCampaignIdAndUserIdAndRecipeId(5L, 1L, 10L)).thenReturn(Optional.empty());
        PlayerIngredientHolding holding = new PlayerIngredientHolding(1L, 5L, 1L, herb(20L), 5);
        when(playerIngredientHoldingRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(5L, 1L, 20L))
                .thenReturn(Optional.of(holding));
        when(brewSessionRepository.save(any())).thenAnswer(inv -> {
            BrewSession s = inv.getArgument(0);
            s.setId(999L);
            return s;
        });

        ResponseEntity<?> response = brewService.start(5L, 10L, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        BrewStartResponseDTO body = (BrewStartResponseDTO) response.getBody();
        assertThat(body.getSessionId()).isEqualTo(999L);
        assertThat(body.getInvestedHours()).isEqualTo(0);
        assertThat(body.getBrewingProgress()).isEqualTo(0);
        assertThat(body.getHours()).isEqualTo(4);
        assertThat(body.getDc()).isEqualTo(15);
        assertThat(holding.getQuantity()).isEqualTo(3);
        verify(playerIngredientHoldingRepository, times(1)).save(holding);
    }

    @Test
    void startChecksAllIngredientsBeforeDeductingAnyOnInsufficientSecondIngredient() {
        Recipe recipe = recipeWithTwoIngredients(10L, 5L, 4, 15, 20L, 2, 21L, 5);
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipe));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(5L, 1L, 10L))
                .thenReturn(Optional.of(new PlayerRecipeProgress(1L, 5L, 1L, 10L, 20, true)));
        when(brewSessionRepository.findByCampaignIdAndUserIdAndRecipeId(5L, 1L, 10L)).thenReturn(Optional.empty());

        PlayerIngredientHolding sufficientHolding = new PlayerIngredientHolding(1L, 5L, 1L, herb(20L), 5);
        PlayerIngredientHolding insufficientHolding = new PlayerIngredientHolding(2L, 5L, 1L, herb(21L), 1);
        when(playerIngredientHoldingRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(5L, 1L, 20L))
                .thenReturn(Optional.of(sufficientHolding));
        when(playerIngredientHoldingRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(5L, 1L, 21L))
                .thenReturn(Optional.of(insufficientHolding));

        ResponseEntity<?> response = brewService.start(5L, 10L, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(playerIngredientHoldingRepository, never()).save(any());
        assertThat(sufficientHolding.getQuantity()).isEqualTo(5);
    }

    // --- roll() ---

    @Test
    void rollReturnsNotFoundWhenSessionMissing() {
        when(brewSessionRepository.findByIdAndCampaignIdAndUserId(999L, 5L, 1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = brewService.roll(5L, 999L, 1L, new BrewRollRequestDTO(DieType.D6, 0));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void rollReturnsBadRequestForInvalidBonus() {
        ResponseEntity<?> response = brewService.roll(5L, 999L, 1L, new BrewRollRequestDTO(DieType.D6, 9));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rollSucceedsWhenProgressExceedsDc() {
        BrewSession session = new BrewSession(999L, 5L, 1L, 10L, 3, 12);
        when(brewSessionRepository.findByIdAndCampaignIdAndUserId(999L, 5L, 1L)).thenReturn(Optional.of(session));
        Recipe recipe = recipeWithOneIngredient(10L, 5L, 4, 15, 20L, 2);
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipe));
        when(diceRoller.roll(DieType.D6)).thenReturn(6);
        when(playerIngredientHoldingRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(5L, 1L, 100L))
                .thenReturn(Optional.empty());

        ResponseEntity<?> response = brewService.roll(5L, 999L, 1L, new BrewRollRequestDTO(DieType.D6, 0));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        BrewRollResponseDTO body = (BrewRollResponseDTO) response.getBody();
        assertThat(body.getOutcome()).isEqualTo(BrewOutcome.SUCCESS);
        assertThat(body.getBrewingProgress()).isEqualTo(18);
        assertThat(body.getResultItem()).isNotNull();
        assertThat(body.getResultItem().getName()).isEqualTo("Minor Healing Potion");
        verify(brewSessionRepository, times(1)).delete(session);
        verify(playerIngredientHoldingRepository, times(1)).save(any());
    }

    @Test
    void rollFailsWhenInvestedHoursReachesLimitWithoutSuccess() {
        BrewSession session = new BrewSession(999L, 5L, 1L, 10L, 3, 5);
        when(brewSessionRepository.findByIdAndCampaignIdAndUserId(999L, 5L, 1L)).thenReturn(Optional.of(session));
        Recipe recipe = recipeWithOneIngredient(10L, 5L, 4, 50, 20L, 2);
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipe));
        when(diceRoller.roll(DieType.D4)).thenReturn(2);

        ResponseEntity<?> response = brewService.roll(5L, 999L, 1L, new BrewRollRequestDTO(DieType.D4, 0));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        BrewRollResponseDTO body = (BrewRollResponseDTO) response.getBody();
        assertThat(body.getOutcome()).isEqualTo(BrewOutcome.FAILED);
        assertThat(body.getInvestedHours()).isEqualTo(4);
        verify(brewSessionRepository, times(1)).delete(session);
        verify(playerIngredientHoldingRepository, never()).save(any());
    }

    @Test
    void rollStaysInProgressBelowDcAndBelowHourLimit() {
        BrewSession session = new BrewSession(999L, 5L, 1L, 10L, 0, 0);
        when(brewSessionRepository.findByIdAndCampaignIdAndUserId(999L, 5L, 1L)).thenReturn(Optional.of(session));
        Recipe recipe = recipeWithOneIngredient(10L, 5L, 10, 50, 20L, 2);
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipe));
        when(diceRoller.roll(DieType.D6)).thenReturn(3);

        ResponseEntity<?> response = brewService.roll(5L, 999L, 1L, new BrewRollRequestDTO(DieType.D6, 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        BrewRollResponseDTO body = (BrewRollResponseDTO) response.getBody();
        assertThat(body.getOutcome()).isEqualTo(BrewOutcome.IN_PROGRESS);
        assertThat(body.getBrewingProgress()).isEqualTo(4);
        assertThat(body.getInvestedHours()).isEqualTo(1);
        verify(brewSessionRepository, never()).delete(any());
        verify(brewSessionRepository, times(1)).save(session);
    }

    @Test
    void rollStaysInProgressWhenProgressEqualsExactlyDc() {
        BrewSession session = new BrewSession(999L, 5L, 1L, 10L, 2, 9);
        when(brewSessionRepository.findByIdAndCampaignIdAndUserId(999L, 5L, 1L)).thenReturn(Optional.of(session));
        Recipe recipe = recipeWithOneIngredient(10L, 5L, 10, 15, 20L, 2);
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipe));
        when(diceRoller.roll(DieType.D6)).thenReturn(4);

        ResponseEntity<?> response = brewService.roll(5L, 999L, 1L, new BrewRollRequestDTO(DieType.D6, 2));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        BrewRollResponseDTO body = (BrewRollResponseDTO) response.getBody();
        assertThat(body.getOutcome()).isEqualTo(BrewOutcome.IN_PROGRESS);
        assertThat(body.getBrewingProgress()).isEqualTo(15);
        assertThat(body.getInvestedHours()).isEqualTo(3);
        verify(brewSessionRepository, never()).delete(any());
        verify(brewSessionRepository, times(1)).save(session);
    }

    // --- abort() ---

    @Test
    void abortReturnsNotFoundWhenSessionMissing() {
        when(brewSessionRepository.findByIdAndCampaignIdAndUserId(999L, 5L, 1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = brewService.abort(5L, 999L, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void abortRefundsIngredientsExactlyAndDeletesSession() {
        BrewSession session = new BrewSession(999L, 5L, 1L, 10L, 2, 8);
        when(brewSessionRepository.findByIdAndCampaignIdAndUserId(999L, 5L, 1L)).thenReturn(Optional.of(session));
        Recipe recipe = recipeWithOneIngredient(10L, 5L, 4, 15, 20L, 3);
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipe));
        PlayerIngredientHolding holding = new PlayerIngredientHolding(1L, 5L, 1L, herb(20L), 1);
        when(playerIngredientHoldingRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(5L, 1L, 20L))
                .thenReturn(Optional.of(holding));

        ResponseEntity<?> response = brewService.abort(5L, 999L, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(holding.getQuantity()).isEqualTo(4);
        verify(playerIngredientHoldingRepository, times(1)).save(holding);
        verify(brewSessionRepository, times(1)).delete(session);
    }

    @Test
    void abortCreatesHoldingIfSomehowMissingRatherThanFailing() {
        BrewSession session = new BrewSession(999L, 5L, 1L, 10L, 1, 3);
        when(brewSessionRepository.findByIdAndCampaignIdAndUserId(999L, 5L, 1L)).thenReturn(Optional.of(session));
        Recipe recipe = recipeWithOneIngredient(10L, 5L, 4, 15, 20L, 2);
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipe));
        when(playerIngredientHoldingRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(5L, 1L, 20L))
                .thenReturn(Optional.empty());

        ResponseEntity<?> response = brewService.abort(5L, 999L, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(playerIngredientHoldingRepository, times(1)).save(any());
        verify(brewSessionRepository, times(1)).delete(session);
    }

    @Test
    void abortRefundsEveryIngredientInAMultiIngredientRecipe() {
        BrewSession session = new BrewSession(999L, 5L, 1L, 10L, 1, 4);
        when(brewSessionRepository.findByIdAndCampaignIdAndUserId(999L, 5L, 1L)).thenReturn(Optional.of(session));
        Recipe recipe = recipeWithTwoIngredients(10L, 5L, 4, 15, 20L, 2, 21L, 3);
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipe));

        PlayerIngredientHolding herbHolding = new PlayerIngredientHolding(1L, 5L, 1L, herb(20L), 0);
        PlayerIngredientHolding sulfurHolding = new PlayerIngredientHolding(2L, 5L, 1L, herb(21L), 1);
        when(playerIngredientHoldingRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(5L, 1L, 20L))
                .thenReturn(Optional.of(herbHolding));
        when(playerIngredientHoldingRepository.findByCampaignIdAndUserIdAndCatalogItem_Id(5L, 1L, 21L))
                .thenReturn(Optional.of(sulfurHolding));

        ResponseEntity<?> response = brewService.abort(5L, 999L, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(herbHolding.getQuantity()).isEqualTo(2);
        assertThat(sulfurHolding.getQuantity()).isEqualTo(4);
        verify(playerIngredientHoldingRepository, times(2)).save(any());
    }
}
