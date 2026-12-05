package org.wolvitor.PotionCraft.controller;

import org.wolvitor.common.auth.AuthContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.PotionCraft.services.RecipeService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.PotionCraft.CreateRecipeIngredientRequestDTO;
import org.wolvitor.dtos.PotionCraft.CreateRecipeRequestDTO;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.dtos.PotionCraft.RecipeDTO;
import org.wolvitor.dtos.PotionCraft.RecipeIngredientDTO;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RecipeController.class)
class RecipeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private RecipeService recipeService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @MockitoBean
    private CampaignRepository campaignRepository;

    @Test
    void getAllRecipesReturnsSeededRecipesWithNestedIngredientsResultItemAndProgress() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        CatalogItemDTO resultItem = new CatalogItemDTO(1L, "Minor Healing Potion", "Restores a small amount of health.", ItemType.MAGIC_ITEMS, Rarity.COMMON, 0.5);
        CatalogItemDTO herb = new CatalogItemDTO(2L, "Sunpetal Herb", "A common healing herb.", ItemType.INGREDIENTS, Rarity.COMMON, 0.1);
        RecipeIngredientDTO ingredient = new RecipeIngredientDTO(herb, 2);
        RecipeDTO recipe = new RecipeDTO(10L, "Minor Healing Potion", resultItem, 2, 10, true, 12, List.of(ingredient));

        when(recipeService.getAllRecipes(eq(5L), eq(1L))).thenReturn(List.of(recipe));

        mockMvc.perform(get("/api/potioncraft/5/recipes").requestAttr(AuthContext.CURRENT_USER_ID, 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].name").value("Minor Healing Potion"))
                .andExpect(jsonPath("$[0].hours").value(2))
                .andExpect(jsonPath("$[0].dc").value(10))
                .andExpect(jsonPath("$[0].learned").value(true))
                .andExpect(jsonPath("$[0].learnedAmount").value(12))
                .andExpect(jsonPath("$[0].itemResult.id").value(1))
                .andExpect(jsonPath("$[0].itemResult.name").value("Minor Healing Potion"))
                .andExpect(jsonPath("$[0].ingredients[0].quantity").value(2))
                .andExpect(jsonPath("$[0].ingredients[0].catalogItem.name").value("Sunpetal Herb"));
    }

    @Test
    void getAllRecipesReturnsEmptyListWhenNoneSeeded() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        when(recipeService.getAllRecipes(eq(5L), eq(1L))).thenReturn(List.of());

        mockMvc.perform(get("/api/potioncraft/5/recipes").requestAttr(AuthContext.CURRENT_USER_ID, 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void getAllRecipesReturns401WhenNoAuthenticatedUser() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        mockMvc.perform(get("/api/potioncraft/5/recipes"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createRecipeReturnsCreatedRecipe() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        CatalogItemDTO resultItem = new CatalogItemDTO(1L, "Minor Healing Potion", null, ItemType.MAGIC_ITEMS, Rarity.COMMON, 0.5);
        RecipeDTO created = new RecipeDTO(10L, "Minor Healing Potion", resultItem, 4, 10, false, 0, List.of());
        CreateRecipeRequestDTO request = new CreateRecipeRequestDTO(
                "Minor Healing Potion", List.of(new CreateRecipeIngredientRequestDTO(2L, 2)), 4, 10, 1L);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(created))
                .when(recipeService).createRecipe(eq(5L), eq(1L), any(CreateRecipeRequestDTO.class));

        mockMvc.perform(post("/api/potioncraft/5/recipes")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.name").value("Minor Healing Potion"));
    }

    @Test
    void createRecipeReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        CreateRecipeRequestDTO request = new CreateRecipeRequestDTO(
                "Minor Healing Potion", List.of(new CreateRecipeIngredientRequestDTO(2L, 2)), 4, 10, 1L);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(recipeService).createRecipe(eq(5L), eq(7L), any(CreateRecipeRequestDTO.class));

        mockMvc.perform(post("/api/potioncraft/5/recipes")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 7L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void aPlayerCannotReadAnotherPlayersRecipeProgress() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        when(campaignRepository.isOwner(5L, 1L)).thenReturn(false);

        mockMvc.perform(get("/api/potioncraft/5/recipes")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 1L)
                        .param("userId", "2"))
                .andExpect(status().isForbidden());

        verify(recipeService, never()).getAllRecipes(any(), any());
    }

    @Test
    void theDmCanReadAPlayersRecipeProgress() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        when(campaignRepository.isOwner(5L, 99L)).thenReturn(true);
        when(recipeService.getAllRecipes(5L, 2L)).thenReturn(List.of());

        mockMvc.perform(get("/api/potioncraft/5/recipes")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .param("userId", "2"))
                .andExpect(status().isOk());

        verify(recipeService).getAllRecipes(5L, 2L);
    }
}
