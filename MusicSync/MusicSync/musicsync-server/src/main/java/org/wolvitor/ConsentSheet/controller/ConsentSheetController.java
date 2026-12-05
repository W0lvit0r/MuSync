package org.wolvitor.ConsentSheet.controller;

import org.wolvitor.common.auth.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.ConsentSheet.services.ConsentSheetService;
import org.wolvitor.dtos.ConsentSheet.UpsertConsentSheetRequestDTO;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class ConsentSheetController {

    private final ConsentSheetService consentSheetService;

    @GetMapping("/{campaignId}/consent-sheet")
    public ResponseEntity<?> getSheet(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long userId) {
        return consentSheetService.getSheet(campaignId, userId);
    }

    @PostMapping("/{campaignId}/consent-sheet")
    public ResponseEntity<?> upsertSheet(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long userId,
            @RequestBody UpsertConsentSheetRequestDTO request) {
        return consentSheetService.upsertSheet(campaignId, userId, request);
    }

    @GetMapping("/{campaignId}/consent-summary")
    public ResponseEntity<?> getSummary(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long userId) {
        return consentSheetService.getSummary(campaignId, userId);
    }
}
