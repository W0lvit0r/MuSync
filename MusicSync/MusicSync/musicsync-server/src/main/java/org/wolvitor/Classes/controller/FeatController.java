package org.wolvitor.Classes.controller;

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
import org.wolvitor.Classes.services.FeatService;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.dtos.Feats.FeatRequestDTO;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class FeatController {

    private final FeatService featService;

    @GetMapping("/{campaignId}/feats")
    public ResponseEntity<?> listFeats(@PathVariable("campaignId") Long campaignId,
                                       @RequestParam("userId") Long userId) {
        return featService.listFeats(campaignId, userId);
    }

    @GetMapping("/{campaignId}/feats/{featId}")
    public ResponseEntity<?> getFeat(@PathVariable("campaignId") Long campaignId,
                                     @PathVariable("featId") Long featId,
                                     @RequestParam("userId") Long userId) {
        return featService.getFeat(campaignId, userId, featId);
    }

    @PostMapping("/{campaignId}/feats")
    public ResponseEntity<?> createFeat(@PathVariable("campaignId") Long campaignId,
                                        @RequestParam("userId") Long userId,
                                        @RequestBody FeatRequestDTO request) {
        return featService.createFeat(campaignId, userId, request);
    }

    // A full replace: prerequisites and repeatable are required (D22, A7).
    @PutMapping("/{campaignId}/feats/{featId}")
    public ResponseEntity<?> updateFeat(@PathVariable("campaignId") Long campaignId,
                                        @PathVariable("featId") Long featId,
                                        @RequestParam("userId") Long userId,
                                        @RequestBody FeatRequestDTO request) {
        return featService.updateFeat(campaignId, userId, featId, request);
    }

    @DeleteMapping("/{campaignId}/feats/{featId}")
    public ResponseEntity<?> deleteFeat(@PathVariable("campaignId") Long campaignId,
                                        @PathVariable("featId") Long featId,
                                        @RequestParam("userId") Long userId) {
        return featService.deleteFeat(campaignId, userId, featId);
    }

    // The feat's feature tree: SpeciesController's routes plus nested Selections.

    @PostMapping("/{campaignId}/feats/{featId}/features")
    public ResponseEntity<?> addFeature(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("featId") Long featId,
            @RequestParam("userId") Long userId,
            @RequestBody FeatureRequestDTO request) {
        return featService.addFeature(campaignId, userId, featId, request);
    }

    @PutMapping("/{campaignId}/feats/{featId}/features/{featureId}")
    public ResponseEntity<?> editFeature(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("featId") Long featId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId,
            @RequestBody FeatureRequestDTO request) {
        return featService.editFeature(campaignId, userId, featId, featureId, request);
    }

    @DeleteMapping("/{campaignId}/feats/{featId}/features/{featureId}")
    public ResponseEntity<?> removeFeature(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("featId") Long featId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId) {
        return featService.removeFeature(campaignId, userId, featId, featureId);
    }

    @PostMapping("/{campaignId}/feats/{featId}/features/{choiceId}/options")
    public ResponseEntity<?> addOption(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("featId") Long featId,
            @PathVariable("choiceId") Long choiceId,
            @RequestParam("userId") Long userId,
            @RequestBody OptionRequestDTO request) {
        return featService.addOption(campaignId, userId, featId, choiceId, request);
    }

    // D6: a Selection nested under an option of a top-level Selection.
    @PostMapping("/{campaignId}/feats/{featId}/features/{optionId}/selections")
    public ResponseEntity<?> addSelection(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("featId") Long featId,
            @PathVariable("optionId") Long optionId,
            @RequestParam("userId") Long userId,
            @RequestBody FeatureRequestDTO request) {
        return featService.addSelection(campaignId, userId, featId, optionId, request);
    }

    @PostMapping("/{campaignId}/feats/{featId}/features/{featureId}/actions")
    public ResponseEntity<?> addAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("featId") Long featId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId,
            @RequestBody ActionRequestDTO request) {
        return featService.addAction(campaignId, userId, featId, featureId, request);
    }

    @PutMapping("/{campaignId}/feats/{featId}/features/{featureId}/actions/{actionId}")
    public ResponseEntity<?> editAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("featId") Long featId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("actionId") Long actionId,
            @RequestParam("userId") Long userId,
            @RequestBody ActionRequestDTO request) {
        return featService.editAction(campaignId, userId, featId, featureId, actionId, request);
    }

    @DeleteMapping("/{campaignId}/feats/{featId}/features/{featureId}/actions/{actionId}")
    public ResponseEntity<?> removeAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("featId") Long featId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("actionId") Long actionId,
            @RequestParam("userId") Long userId) {
        return featService.removeAction(campaignId, userId, featId, featureId, actionId);
    }

    @PostMapping("/{campaignId}/feats/{featId}/features/{featureId}/passives")
    public ResponseEntity<?> addPassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("featId") Long featId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId,
            @RequestBody PassiveRequestDTO request) {
        return featService.addPassive(campaignId, userId, featId, featureId, request);
    }

    @PutMapping("/{campaignId}/feats/{featId}/features/{featureId}/passives/{passiveId}")
    public ResponseEntity<?> editPassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("featId") Long featId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId,
            @RequestBody PassiveRequestDTO request) {
        return featService.editPassive(campaignId, userId, featId, featureId, passiveId, request);
    }

    @DeleteMapping("/{campaignId}/feats/{featId}/features/{featureId}/passives/{passiveId}")
    public ResponseEntity<?> removePassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("featId") Long featId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId) {
        return featService.removePassive(campaignId, userId, featId, featureId, passiveId);
    }

    @PostMapping("/{campaignId}/feats/{featId}/features/{featureId}/passives/{passiveId}/effects")
    public ResponseEntity<?> addEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("featId") Long featId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId,
            @RequestBody EffectRequestDTO request) {
        return featService.addEffect(campaignId, userId, featId, featureId, passiveId, request);
    }

    @PutMapping("/{campaignId}/feats/{featId}/features/{featureId}/passives/{passiveId}/effects/{effectType}/{effectId}")
    public ResponseEntity<?> editEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("featId") Long featId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @PathVariable("effectType") String effectType,
            @PathVariable("effectId") Long effectId,
            @RequestParam("userId") Long userId,
            @RequestBody EffectRequestDTO request) {
        return featService.editEffect(campaignId, userId, featId, featureId, passiveId, effectType, effectId, request);
    }

    @DeleteMapping("/{campaignId}/feats/{featId}/features/{featureId}/passives/{passiveId}/effects/{effectType}/{effectId}")
    public ResponseEntity<?> removeEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("featId") Long featId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @PathVariable("effectType") String effectType,
            @PathVariable("effectId") Long effectId,
            @RequestParam("userId") Long userId) {
        return featService.removeEffect(campaignId, userId, featId, featureId, passiveId, effectType, effectId);
    }
}
