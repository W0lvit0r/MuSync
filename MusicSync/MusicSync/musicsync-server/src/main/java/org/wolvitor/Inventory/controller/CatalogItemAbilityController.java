package org.wolvitor.Inventory.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.wolvitor.Inventory.services.ItemAbilityService;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;

// Actions, Passives and Effects of a catalog item (MUSYNC-221) -- same shapes
// as the class Feature routes in ClassController.
@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class CatalogItemAbilityController {

    private final ItemAbilityService itemAbilityService;

    @PostMapping("/{campaignId}/catalog/{itemId}/actions")
    public ResponseEntity<?> addAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("itemId") Long itemId,
            @RequestParam("userId") Long userId,
            @RequestBody ActionRequestDTO request) {
        return itemAbilityService.addAction(campaignId, userId, itemId, request);
    }

    @PutMapping("/{campaignId}/catalog/{itemId}/actions/{actionId}")
    public ResponseEntity<?> editAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("itemId") Long itemId,
            @PathVariable("actionId") Long actionId,
            @RequestParam("userId") Long userId,
            @RequestBody ActionRequestDTO request) {
        return itemAbilityService.editAction(campaignId, userId, itemId, actionId, request);
    }

    @DeleteMapping("/{campaignId}/catalog/{itemId}/actions/{actionId}")
    public ResponseEntity<?> removeAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("itemId") Long itemId,
            @PathVariable("actionId") Long actionId,
            @RequestParam("userId") Long userId) {
        return itemAbilityService.removeAction(campaignId, userId, itemId, actionId);
    }

    @PostMapping("/{campaignId}/catalog/{itemId}/passives")
    public ResponseEntity<?> addPassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("itemId") Long itemId,
            @RequestParam("userId") Long userId,
            @RequestBody PassiveRequestDTO request) {
        return itemAbilityService.addPassive(campaignId, userId, itemId, request);
    }

    @PutMapping("/{campaignId}/catalog/{itemId}/passives/{passiveId}")
    public ResponseEntity<?> editPassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("itemId") Long itemId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId,
            @RequestBody PassiveRequestDTO request) {
        return itemAbilityService.editPassive(campaignId, userId, itemId, passiveId, request);
    }

    @DeleteMapping("/{campaignId}/catalog/{itemId}/passives/{passiveId}")
    public ResponseEntity<?> removePassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("itemId") Long itemId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId) {
        return itemAbilityService.removePassive(campaignId, userId, itemId, passiveId);
    }

    @PostMapping("/{campaignId}/catalog/{itemId}/passives/{passiveId}/effects")
    public ResponseEntity<?> addEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("itemId") Long itemId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId,
            @RequestBody EffectRequestDTO request) {
        return itemAbilityService.addEffect(campaignId, userId, itemId, passiveId, request);
    }

    @PutMapping("/{campaignId}/catalog/{itemId}/passives/{passiveId}/effects/{effectType}/{effectId}")
    public ResponseEntity<?> editEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("itemId") Long itemId,
            @PathVariable("passiveId") Long passiveId,
            @PathVariable("effectType") String effectType,
            @PathVariable("effectId") Long effectId,
            @RequestParam("userId") Long userId,
            @RequestBody EffectRequestDTO request) {
        return itemAbilityService.editEffect(campaignId, userId, itemId, passiveId, effectType, effectId, request);
    }

    @DeleteMapping("/{campaignId}/catalog/{itemId}/passives/{passiveId}/effects/{effectType}/{effectId}")
    public ResponseEntity<?> removeEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("itemId") Long itemId,
            @PathVariable("passiveId") Long passiveId,
            @PathVariable("effectType") String effectType,
            @PathVariable("effectId") Long effectId,
            @RequestParam("userId") Long userId) {
        return itemAbilityService.removeEffect(campaignId, userId, itemId, passiveId, effectType, effectId);
    }
}
