package org.wolvitor.Inventory.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.wolvitor.Inventory.services.CatalogService;
import org.wolvitor.dtos.Inventory.CatalogItemRequestDTO;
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

    @GetMapping("/{campaignId}/catalog/{itemId}")
    public ResponseEntity<?> getCatalogItem(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("itemId") Long itemId,
            @RequestParam("userId") Long userId) {
        return catalogService.getCatalogItem(campaignId, userId, itemId);
    }

    @PostMapping("/{campaignId}/catalog")
    public ResponseEntity<?> createCatalogItem(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId,
            @RequestBody CatalogItemRequestDTO request) {
        return catalogService.createCatalogItem(campaignId, userId, request);
    }

    @PutMapping("/{campaignId}/catalog/{itemId}")
    public ResponseEntity<?> updateCatalogItem(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("itemId") Long itemId,
            @RequestParam("userId") Long userId,
            @RequestBody CatalogItemRequestDTO request) {
        return catalogService.updateCatalogItem(campaignId, userId, itemId, request);
    }

    @DeleteMapping("/{campaignId}/catalog/{itemId}")
    public ResponseEntity<?> deleteCatalogItem(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("itemId") Long itemId,
            @RequestParam("userId") Long userId) {
        return catalogService.deleteCatalogItem(campaignId, userId, itemId);
    }
}
