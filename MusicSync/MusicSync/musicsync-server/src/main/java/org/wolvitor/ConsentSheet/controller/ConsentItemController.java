package org.wolvitor.ConsentSheet.controller;

import org.wolvitor.common.auth.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.ConsentSheet.services.ConsentItemService;
import org.wolvitor.dtos.ConsentSheet.ConsentItemRequestDTO;

// The DM-only blueprint of a campaign's consent sheet. The answers themselves
// live on ConsentSheetController.
@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class ConsentItemController {

    private final ConsentItemService consentItemService;

    @GetMapping("/{campaignId}/consent-items")
    public ResponseEntity<?> listItems(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long userId) {
        return consentItemService.listItems(campaignId, userId);
    }

    @PostMapping("/{campaignId}/consent-items")
    public ResponseEntity<?> createItem(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long userId,
            @RequestBody ConsentItemRequestDTO request) {
        return consentItemService.createItem(campaignId, userId, request);
    }

    @PatchMapping("/{campaignId}/consent-items/{itemId}")
    public ResponseEntity<?> renameItem(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("itemId") Long itemId,
            @CurrentUser Long userId,
            @RequestBody ConsentItemRequestDTO request) {
        return consentItemService.renameItem(campaignId, userId, itemId, request);
    }

    @DeleteMapping("/{campaignId}/consent-items/{itemId}")
    public ResponseEntity<?> deleteItem(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("itemId") Long itemId,
            @CurrentUser Long userId) {
        return consentItemService.deleteItem(campaignId, userId, itemId);
    }
}
