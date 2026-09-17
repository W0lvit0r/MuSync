package org.wolvitor.Inventory.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.Inventory.services.CatalogService;
import org.wolvitor.dtos.Inventory.CreateCatalogItemRequestDTO;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;

import java.util.List;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class CatalogController {

    private final CatalogService catalogService;

    @GetMapping("/{campaignId}/catalog")
    public ResponseEntity<List<CatalogItemDTO>> getCatalog(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId,
            @RequestParam(value = "category", required = false) ItemCategory category,
            @RequestParam(value = "itemType", required = false) ItemType itemType) {
        return ResponseEntity.ok(catalogService.listCatalog(campaignId, category, itemType));
    }

    @PostMapping("/{campaignId}/catalog")
    public ResponseEntity<?> createCatalogItem(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId,
            @RequestBody CreateCatalogItemRequestDTO request) {
        return catalogService.createCatalogItem(campaignId, userId, request);
    }
}
