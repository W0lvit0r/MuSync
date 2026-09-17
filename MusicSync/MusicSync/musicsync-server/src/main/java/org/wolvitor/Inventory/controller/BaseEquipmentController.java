package org.wolvitor.Inventory.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.wolvitor.Inventory.services.BaseEquipmentService;

// Read-only on purpose (MUSYNC-189): base armor/weapons only change through
// Flyway migrations, so there are no POST/PUT/DELETE routes.
@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class BaseEquipmentController {

    private final BaseEquipmentService baseEquipmentService;

    @GetMapping("/{campaignId}/base-armors")
    public ResponseEntity<?> listBaseArmors(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId) {
        return baseEquipmentService.listBaseArmors(campaignId, userId);
    }

    @GetMapping("/{campaignId}/base-weapons")
    public ResponseEntity<?> listBaseWeapons(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId) {
        return baseEquipmentService.listBaseWeapons(campaignId, userId);
    }
}
