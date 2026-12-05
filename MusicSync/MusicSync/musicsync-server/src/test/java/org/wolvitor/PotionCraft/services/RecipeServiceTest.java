package org.wolvitor.PotionCraft.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.PotionCraft.entities.PlayerRecipeProgress;
import org.wolvitor.PotionCraft.entities.Recipe;
import org.wolvitor.PotionCraft.entities.RecipeIngredient;
import org.wolvitor.PotionCraft.repos.PlayerRecipeProgressRepository;
import org.wolvitor.PotionCraft.repos.RecipeRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.dtos.PotionCraft.CreateRecipeIngredientRequestDTO;
import org.wolvitor.dtos.PotionCraft.CreateRecipeRequestDTO;
import org.wolvitor.dtos.PotionCraft.RecipeDTO;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecipeServiceTest {

    @Mock
    private RecipeRepository recipeRepository;

    @Mock
    private PlayerRecipeProgressRepository playerRecipeProgressRepository;

    @Mock
    private CampaignRepository campaignRepository;

    @Mock
    private CatalogItemRepository catalogItemRepository;

    @InjectMocks
    private RecipeService recipeService;

    private static final Long CAMPAIGN_ID = 99L;
    private static final Long DM_ID = 1L;

    private Campaign campaignWithOwner(long ownerId) {
        User owner = new User(ownerId, "DM", "dm@example.invalid", null, null, true, null, null);
        return new Campaign(CAMPAIGN_ID, "Test Campaign", "code", Collections.singletonList(owner), owner, Collections.emptyList(), null);
    }

    private CatalogItem herb(Long id, Long campaignId) {
        CatalogItem item = new CatalogItem(id, "Sunpetal Herb", null, ItemType.INGREDIENTS, Rarity.COMMON, 0.1);
        item.setCampaignId(campaignId);
        return item;
    }

    private CatalogItem potion(Long id) {
        return new CatalogItem(id, "Minor Healing Potion", null, ItemType.MAGIC_ITEMS, Rarity.COMMON, 0.5);
    }

    private CreateRecipeRequestDTO validRequest() {
        return new CreateRecipeRequestDTO(
                "Minor Healing Potion",
                List.of(new CreateRecipeIngredientRequestDTO(2L, 2)),
                4, 10, 1L);
    }

    @Test
    void mapsRecipeEntityToDtoWithNestedIngredientsAndResultItem() {
        CatalogItem resultItem = new CatalogItem(1L, "Minor Healing Potion", "Restores health.", ItemType.MAGIC_ITEMS, Rarity.COMMON, 0.5);
        CatalogItem herb = new CatalogItem(2L, "Sunpetal Herb", "A herb.", ItemType.INGREDIENTS, Rarity.COMMON, 0.1);

        Recipe recipe = new Recipe(10L, "Minor Healing Potion", null, resultItem, 2, 10, new ArrayList<>());
        recipe.getIngredients().add(new RecipeIngredient(20L, recipe, herb, 2));

        when(recipeRepository.findByCampaignId(99L)).thenReturn(List.of(recipe));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserId(99L, 1L)).thenReturn(List.of());

        List<RecipeDTO> result = recipeService.getAllRecipes(99L, 1L);

        assertThat(result).hasSize(1);
        RecipeDTO dto = result.get(0);
        assertThat(dto.getId()).isEqualTo(10L);
        assertThat(dto.getName()).isEqualTo("Minor Healing Potion");
        assertThat(dto.getHours()).isEqualTo(2);
        assertThat(dto.getDc()).isEqualTo(10);
        assertThat(dto.getLearned()).isFalse();
        assertThat(dto.getLearnedAmount()).isEqualTo(0);

        assertThat(dto.getItemResult().getId()).isEqualTo(1L);
        assertThat(dto.getItemResult().getName()).isEqualTo("Minor Healing Potion");
        assertThat(dto.getItemResult().getDescription()).isEqualTo("Restores health.");
        assertThat(dto.getItemResult().getItemType()).isEqualTo(ItemType.MAGIC_ITEMS);
        assertThat(dto.getItemResult().getRarity()).isEqualTo(Rarity.COMMON);
        assertThat(dto.getItemResult().getWeight()).isEqualTo(0.5);

        assertThat(dto.getIngredients()).hasSize(1);
        assertThat(dto.getIngredients().get(0).getQuantity()).isEqualTo(2);
        assertThat(dto.getIngredients().get(0).getCatalogItem().getId()).isEqualTo(2L);
        assertThat(dto.getIngredients().get(0).getCatalogItem().getName()).isEqualTo("Sunpetal Herb");
        assertThat(dto.getIngredients().get(0).getCatalogItem().getDescription()).isEqualTo("A herb.");
        assertThat(dto.getIngredients().get(0).getCatalogItem().getItemType()).isEqualTo(ItemType.INGREDIENTS);
        assertThat(dto.getIngredients().get(0).getCatalogItem().getRarity()).isEqualTo(Rarity.COMMON);
        assertThat(dto.getIngredients().get(0).getCatalogItem().getWeight()).isEqualTo(0.1);
    }

    @Test
    void returnsEmptyListWhenNoRecipesExist() {
        when(recipeRepository.findByCampaignId(99L)).thenReturn(List.of());
        when(playerRecipeProgressRepository.findByCampaignIdAndUserId(99L, 1L)).thenReturn(List.of());

        List<RecipeDTO> result = recipeService.getAllRecipes(99L, 1L);

        assertThat(result).isEmpty();
    }

    @Test
    void mergesCallingUsersProgressIntoLearnedFields() {
        CatalogItem item = new CatalogItem(1L, "Test Item", null, ItemType.MISC, null, null);
        Recipe recipe = new Recipe(10L, "Test Recipe", null, item, 2, 10, new ArrayList<>());

        when(recipeRepository.findByCampaignId(99L)).thenReturn(List.of(recipe));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserId(99L, 1L))
                .thenReturn(List.of(new PlayerRecipeProgress(500L, 99L, 1L, 10L, 7, false)));

        List<RecipeDTO> result = recipeService.getAllRecipes(99L, 1L);

        assertThat(result.get(0).getLearned()).isFalse();
        assertThat(result.get(0).getLearnedAmount()).isEqualTo(7);
    }

    @Test
    void twoDifferentUsersSeeIndependentProgressForSameRecipe() {
        CatalogItem item = new CatalogItem(1L, "Test Item", null, ItemType.MISC, null, null);
        Recipe recipe = new Recipe(10L, "Test Recipe", null, item, 2, 10, new ArrayList<>());

        when(recipeRepository.findByCampaignId(99L)).thenReturn(List.of(recipe));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserId(99L, 1L))
                .thenReturn(List.of(new PlayerRecipeProgress(500L, 99L, 1L, 10L, 7, false)));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserId(99L, 2L))
                .thenReturn(List.of(new PlayerRecipeProgress(501L, 99L, 2L, 10L, 15, true)));

        RecipeDTO forUser1 = recipeService.getAllRecipes(99L, 1L).get(0);
        RecipeDTO forUser2 = recipeService.getAllRecipes(99L, 2L).get(0);

        assertThat(forUser1.getLearnedAmount()).isEqualTo(7);
        assertThat(forUser1.getLearned()).isFalse();
        assertThat(forUser2.getLearnedAmount()).isEqualTo(15);
        assertThat(forUser2.getLearned()).isTrue();
    }

    @Test
    void mergesProgressIndependentlyAcrossMultipleRecipesInOneCall() {
        CatalogItem item = new CatalogItem(1L, "Test Item", null, ItemType.MISC, null, null);
        Recipe recipeWithProgress = new Recipe(10L, "Recipe With Progress", null, item, 2, 10, new ArrayList<>());
        Recipe recipeWithoutProgress = new Recipe(11L, "Recipe Without Progress", null, item, 3, 15, new ArrayList<>());

        when(recipeRepository.findByCampaignId(99L)).thenReturn(List.of(recipeWithProgress, recipeWithoutProgress));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserId(99L, 1L))
                .thenReturn(List.of(new PlayerRecipeProgress(500L, 99L, 1L, 10L, 7, false)));

        List<RecipeDTO> result = recipeService.getAllRecipes(99L, 1L);

        assertThat(result).hasSize(2);
        RecipeDTO withProgress = result.stream().filter(r -> r.getId().equals(10L)).findFirst().orElseThrow();
        RecipeDTO withoutProgress = result.stream().filter(r -> r.getId().equals(11L)).findFirst().orElseThrow();

        assertThat(withProgress.getLearnedAmount()).isEqualTo(7);
        assertThat(withProgress.getLearned()).isFalse();
        assertThat(withoutProgress.getLearnedAmount()).isEqualTo(0);
        assertThat(withoutProgress.getLearned()).isFalse();
    }

    // --- createRecipe ---

    @Test
    void createRecipeByDmSavesRecipeWithIngredientsAndResultItem() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaignWithOwner(DM_ID)));
        when(catalogItemRepository.findById(1L)).thenReturn(Optional.of(potion(1L)));
        when(catalogItemRepository.findById(2L)).thenReturn(Optional.of(herb(2L, null)));
        when(recipeRepository.save(any(Recipe.class))).thenAnswer(i -> {
            Recipe r = i.getArgument(0);
            r.setId(10L);
            return r;
        });

        ResponseEntity<?> response = recipeService.createRecipe(CAMPAIGN_ID, DM_ID, validRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ArgumentCaptor<Recipe> captor = ArgumentCaptor.forClass(Recipe.class);
        verify(recipeRepository).save(captor.capture());
        Recipe saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("Minor Healing Potion");
        assertThat(saved.getHours()).isEqualTo(4);
        assertThat(saved.getDc()).isEqualTo(10);
        assertThat(saved.getItemResult().getId()).isEqualTo(1L);
        assertThat(saved.getIngredients()).hasSize(1);
        assertThat(saved.getIngredients().get(0).getQuantity()).isEqualTo(2);
        assertThat(saved.getIngredients().get(0).getCatalogItem().getId()).isEqualTo(2L);

        RecipeDTO body = (RecipeDTO) response.getBody();
        assertThat(body.getId()).isEqualTo(10L);
        assertThat(body.getLearned()).isFalse();
        assertThat(body.getLearnedAmount()).isEqualTo(0);
    }

    @Test
    void createRecipeAcceptsAHomebrewIngredientBelongingToTheSameCampaign() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaignWithOwner(DM_ID)));
        when(catalogItemRepository.findById(1L)).thenReturn(Optional.of(potion(1L)));
        when(catalogItemRepository.findById(2L)).thenReturn(Optional.of(herb(2L, CAMPAIGN_ID)));
        when(recipeRepository.save(any(Recipe.class))).thenAnswer(i -> i.getArgument(0));

        ResponseEntity<?> response = recipeService.createRecipe(CAMPAIGN_ID, DM_ID, validRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void createRecipeByNonDmIsForbidden() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaignWithOwner(DM_ID)));

        ResponseEntity<?> response = recipeService.createRecipe(CAMPAIGN_ID, 2L, validRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void createRecipeCampaignNotFoundIs404() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.empty());

        ResponseEntity<?> response = recipeService.createRecipe(CAMPAIGN_ID, DM_ID, validRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void createRecipeMissingNameIsBadRequest() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaignWithOwner(DM_ID)));
        CreateRecipeRequestDTO request = validRequest();
        request.setName(" ");

        ResponseEntity<?> response = recipeService.createRecipe(CAMPAIGN_ID, DM_ID, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createRecipeMissingHoursIsBadRequest() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaignWithOwner(DM_ID)));
        CreateRecipeRequestDTO request = validRequest();
        request.setHours(null);

        ResponseEntity<?> response = recipeService.createRecipe(CAMPAIGN_ID, DM_ID, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createRecipeMissingDcIsBadRequest() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaignWithOwner(DM_ID)));
        CreateRecipeRequestDTO request = validRequest();
        request.setDc(null);

        ResponseEntity<?> response = recipeService.createRecipe(CAMPAIGN_ID, DM_ID, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createRecipeMissingResultItemIsBadRequest() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaignWithOwner(DM_ID)));
        CreateRecipeRequestDTO request = validRequest();
        request.setItemResultCatalogItemId(null);

        ResponseEntity<?> response = recipeService.createRecipe(CAMPAIGN_ID, DM_ID, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createRecipeWithNoIngredientsIsBadRequest() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaignWithOwner(DM_ID)));
        CreateRecipeRequestDTO request = validRequest();
        request.setIngredients(List.of());

        ResponseEntity<?> response = recipeService.createRecipe(CAMPAIGN_ID, DM_ID, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createRecipeWithMoreThanSixIngredientsIsBadRequest() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaignWithOwner(DM_ID)));
        CreateRecipeRequestDTO request = validRequest();
        request.setIngredients(List.of(
                new CreateRecipeIngredientRequestDTO(2L, 1), new CreateRecipeIngredientRequestDTO(3L, 1),
                new CreateRecipeIngredientRequestDTO(4L, 1), new CreateRecipeIngredientRequestDTO(5L, 1),
                new CreateRecipeIngredientRequestDTO(6L, 1), new CreateRecipeIngredientRequestDTO(7L, 1),
                new CreateRecipeIngredientRequestDTO(8L, 1)));

        ResponseEntity<?> response = recipeService.createRecipe(CAMPAIGN_ID, DM_ID, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createRecipeWithDuplicateIngredientIsBadRequest() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaignWithOwner(DM_ID)));
        CreateRecipeRequestDTO request = validRequest();
        request.setIngredients(List.of(
                new CreateRecipeIngredientRequestDTO(2L, 1), new CreateRecipeIngredientRequestDTO(2L, 3)));

        ResponseEntity<?> response = recipeService.createRecipe(CAMPAIGN_ID, DM_ID, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createRecipeWithZeroQuantityIngredientIsBadRequest() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaignWithOwner(DM_ID)));
        CreateRecipeRequestDTO request = validRequest();
        request.setIngredients(List.of(new CreateRecipeIngredientRequestDTO(2L, 0)));

        ResponseEntity<?> response = recipeService.createRecipe(CAMPAIGN_ID, DM_ID, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createRecipeWithUnknownResultItemIs404() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaignWithOwner(DM_ID)));
        when(catalogItemRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = recipeService.createRecipe(CAMPAIGN_ID, DM_ID, validRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void createRecipeWithUnknownIngredientItemIs404() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaignWithOwner(DM_ID)));
        when(catalogItemRepository.findById(1L)).thenReturn(Optional.of(potion(1L)));
        when(catalogItemRepository.findById(2L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = recipeService.createRecipe(CAMPAIGN_ID, DM_ID, validRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void createRecipeWithIngredientFromAnotherCampaignIs404() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaignWithOwner(DM_ID)));
        when(catalogItemRepository.findById(1L)).thenReturn(Optional.of(potion(1L)));
        when(catalogItemRepository.findById(2L)).thenReturn(Optional.of(herb(2L, 12345L)));

        ResponseEntity<?> response = recipeService.createRecipe(CAMPAIGN_ID, DM_ID, validRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void createRecipeWithResultItemFromAnotherCampaignIs404() {
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(campaignWithOwner(DM_ID)));
        CatalogItem foreignPotion = potion(1L);
        foreignPotion.setCampaignId(12345L);
        when(catalogItemRepository.findById(1L)).thenReturn(Optional.of(foreignPotion));

        ResponseEntity<?> response = recipeService.createRecipe(CAMPAIGN_ID, DM_ID, validRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
