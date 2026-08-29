package org.wolvitor.PotionCraft.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.PotionCraft.entities.PlayerRecipeProgress;
import org.wolvitor.PotionCraft.entities.Recipe;
import org.wolvitor.PotionCraft.repos.PlayerRecipeProgressRepository;
import org.wolvitor.PotionCraft.repos.RecipeRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.dtos.PotionCraft.LearnRequestDTO;
import org.wolvitor.dtos.PotionCraft.LearnResponseDTO;
import org.wolvitor.enums.DieType;
import org.wolvitor.enums.ItemCategory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecipeLearnServiceTest {

    @Mock
    private RecipeRepository recipeRepository;

    @Mock
    private PlayerRecipeProgressRepository playerRecipeProgressRepository;

    @Mock
    private DiceRoller diceRoller;

    @InjectMocks
    private RecipeLearnService recipeLearnService;

    private Campaign campaign(Long id) {
        return new Campaign(id, "Test Campaign", "CODE", new ArrayList<>(), null, new ArrayList<>(), null);
    }

    private Recipe recipeInCampaign(Long recipeId, Long campaignId, int dc) {
        CatalogItem item = new CatalogItem(1L, "Test Item", null, ItemCategory.MISC, null, null);
        return new Recipe(recipeId, "Test Recipe", campaign(campaignId), item, 2, dc, new ArrayList<>());
    }

    @Test
    void accumulatesLearnedAmountAcrossCalls() {
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipeInCampaign(10L, 5L, 20)));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(5L, 1L, 10L))
                .thenReturn(Optional.of(new PlayerRecipeProgress(100L, 5L, 1L, 10L, 6, false)));
        when(diceRoller.roll(DieType.D6)).thenReturn(4);

        LearnRequestDTO request = new LearnRequestDTO(DieType.D6, 2);
        ResponseEntity<?> response = recipeLearnService.learn(5L, 10L, 1L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        LearnResponseDTO body = (LearnResponseDTO) response.getBody();
        assertThat(body.getRoll()).isEqualTo(4);
        assertThat(body.getTotal()).isEqualTo(6);
        assertThat(body.getLearnedAmount()).isEqualTo(12);
        assertThat(body.getLearned()).isFalse();
    }

    @Test
    void createsNewProgressRowInitializedToZeroWhenNoneExistsYet() {
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipeInCampaign(10L, 5L, 20)));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(5L, 1L, 10L))
                .thenReturn(Optional.empty());
        when(diceRoller.roll(DieType.D4)).thenReturn(3);

        LearnRequestDTO request = new LearnRequestDTO(DieType.D4, 1);
        ResponseEntity<?> response = recipeLearnService.learn(5L, 10L, 1L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        LearnResponseDTO body = (LearnResponseDTO) response.getBody();
        assertThat(body.getLearnedAmount()).isEqualTo(4);
        assertThat(body.getLearned()).isFalse();
    }

    @Test
    void crossingDcFlipsLearnedToTrue() {
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipeInCampaign(10L, 5L, 10)));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(5L, 1L, 10L))
                .thenReturn(Optional.of(new PlayerRecipeProgress(100L, 5L, 1L, 10L, 8, false)));
        when(diceRoller.roll(DieType.D6)).thenReturn(5);

        LearnRequestDTO request = new LearnRequestDTO(DieType.D6, 0);
        ResponseEntity<?> response = recipeLearnService.learn(5L, 10L, 1L, request);

        LearnResponseDTO body = (LearnResponseDTO) response.getBody();
        assertThat(body.getLearnedAmount()).isEqualTo(13);
        assertThat(body.getLearned()).isTrue();
    }

    @Test
    void rejectsFurtherCallsOnceAlreadyLearned() {
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipeInCampaign(10L, 5L, 10)));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(5L, 1L, 10L))
                .thenReturn(Optional.of(new PlayerRecipeProgress(100L, 5L, 1L, 10L, 15, true)));

        LearnRequestDTO request = new LearnRequestDTO(DieType.D6, 0);
        ResponseEntity<?> response = recipeLearnService.learn(5L, 10L, 1L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void rejectsRecipeThatDoesNotBelongToTheCampaignInTheRequest() {
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipeInCampaign(10L, 999L, 10)));

        LearnRequestDTO request = new LearnRequestDTO(DieType.D6, 0);
        ResponseEntity<?> response = recipeLearnService.learn(5L, 10L, 1L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void rejectsUnknownRecipe() {
        when(recipeRepository.findById(10L)).thenReturn(Optional.empty());

        LearnRequestDTO request = new LearnRequestDTO(DieType.D6, 0);
        ResponseEntity<?> response = recipeLearnService.learn(5L, 10L, 1L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void rejectsBonusOutOfRange() {
        LearnRequestDTO request = new LearnRequestDTO(DieType.D6, 6);
        ResponseEntity<?> response = recipeLearnService.learn(5L, 10L, 1L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsMissingDie() {
        LearnRequestDTO request = new LearnRequestDTO(null, 2);
        ResponseEntity<?> response = recipeLearnService.learn(5L, 10L, 1L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void returnsConflictOnConcurrentInsertRace() {
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipeInCampaign(10L, 5L, 20)));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(5L, 1L, 10L))
                .thenReturn(Optional.empty());
        when(diceRoller.roll(any())).thenReturn(3);
        when(playerRecipeProgressRepository.save(any())).thenThrow(new DataIntegrityViolationException("duplicate"));

        LearnRequestDTO request = new LearnRequestDTO(DieType.D6, 1);
        ResponseEntity<?> response = recipeLearnService.learn(5L, 10L, 1L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void learnedFlipsTrueWhenLearnedAmountExactlyEqualsDc() {
        when(recipeRepository.findById(10L)).thenReturn(Optional.of(recipeInCampaign(10L, 5L, 20)));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserIdAndRecipeId(5L, 1L, 10L))
                .thenReturn(Optional.of(new PlayerRecipeProgress(100L, 5L, 1L, 10L, 15, false)));
        when(diceRoller.roll(DieType.D4)).thenReturn(3);

        LearnRequestDTO request = new LearnRequestDTO(DieType.D4, 2);
        ResponseEntity<?> response = recipeLearnService.learn(5L, 10L, 1L, request);

        LearnResponseDTO body = (LearnResponseDTO) response.getBody();
        assertThat(body.getLearnedAmount()).isEqualTo(20);
        assertThat(body.getLearned()).isTrue();
    }
}
