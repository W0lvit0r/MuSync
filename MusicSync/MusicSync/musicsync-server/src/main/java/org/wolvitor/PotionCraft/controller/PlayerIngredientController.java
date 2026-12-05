package org.wolvitor.PotionCraft.controller;

import org.wolvitor.common.auth.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.PotionCraft.services.PlayerIngredientService;
import org.wolvitor.dtos.PotionCraft.PlayerIngredientDTO;

import java.util.List;

@RestController
@RequestMapping("api/potioncraft")
@RequiredArgsConstructor
public class PlayerIngredientController {

    private final PlayerIngredientService playerIngredientService;

    @GetMapping("/{campaignId}/ingredients")
    public ResponseEntity<List<PlayerIngredientDTO>> getIngredientHoldings(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long userId) {
        return ResponseEntity.ok().body(playerIngredientService.getIngredientHoldings(campaignId, userId));
    }
}
