package org.wolvitor.dtos.PotionCraft;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.common.CatalogItemDTO;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class RecipeDTO {
    private Long id;

    private String name;

    private CatalogItemDTO itemResult;

    private Integer hours;

    private Integer dc;

    private Boolean learned;

    private Integer learnedAmount;

    private List<RecipeIngredientDTO> ingredients;
}
