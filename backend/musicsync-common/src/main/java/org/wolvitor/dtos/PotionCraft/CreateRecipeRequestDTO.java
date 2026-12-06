package org.wolvitor.dtos.PotionCraft;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class CreateRecipeRequestDTO {
    private String name;
    private List<CreateRecipeIngredientRequestDTO> ingredients;
    private Integer hours;
    private Integer dc;
    private Long itemResultCatalogItemId;
}
