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
import org.wolvitor.Classes.services.BackgroundService;
import org.wolvitor.dtos.Backgrounds.BackgroundRequestDTO;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class BackgroundController {

    private final BackgroundService backgroundService;

    @GetMapping("/{campaignId}/backgrounds")
    public ResponseEntity<?> listBackgrounds(@PathVariable("campaignId") Long campaignId,
                                             @RequestParam("userId") Long userId) {
        return backgroundService.listBackgrounds(campaignId, userId);
    }

    @GetMapping("/{campaignId}/backgrounds/{backgroundId}")
    public ResponseEntity<?> getBackground(@PathVariable("campaignId") Long campaignId,
                                           @PathVariable("backgroundId") Long backgroundId,
                                           @RequestParam("userId") Long userId) {
        return backgroundService.getBackground(campaignId, userId, backgroundId);
    }

    @PostMapping("/{campaignId}/backgrounds")
    public ResponseEntity<?> createBackground(@PathVariable("campaignId") Long campaignId,
                                              @RequestParam("userId") Long userId,
                                              @RequestBody BackgroundRequestDTO request) {
        return backgroundService.createBackground(campaignId, userId, request);
    }

    // A full replace: gold and equipment are required, [] for no equipment.
    @PutMapping("/{campaignId}/backgrounds/{backgroundId}")
    public ResponseEntity<?> updateBackground(@PathVariable("campaignId") Long campaignId,
                                              @PathVariable("backgroundId") Long backgroundId,
                                              @RequestParam("userId") Long userId,
                                              @RequestBody BackgroundRequestDTO request) {
        return backgroundService.updateBackground(campaignId, userId, backgroundId, request);
    }

    @DeleteMapping("/{campaignId}/backgrounds/{backgroundId}")
    public ResponseEntity<?> deleteBackground(@PathVariable("campaignId") Long campaignId,
                                              @PathVariable("backgroundId") Long backgroundId,
                                              @RequestParam("userId") Long userId) {
        return backgroundService.deleteBackground(campaignId, userId, backgroundId);
    }

    // The background's feature tree: FeatController's routes without nested Selections.

    @PostMapping("/{campaignId}/backgrounds/{backgroundId}/features")
    public ResponseEntity<?> addFeature(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("backgroundId") Long backgroundId,
            @RequestParam("userId") Long userId,
            @RequestBody FeatureRequestDTO request) {
        return backgroundService.addFeature(campaignId, userId, backgroundId, request);
    }

    @PutMapping("/{campaignId}/backgrounds/{backgroundId}/features/{featureId}")
    public ResponseEntity<?> editFeature(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("backgroundId") Long backgroundId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId,
            @RequestBody FeatureRequestDTO request) {
        return backgroundService.editFeature(campaignId, userId, backgroundId, featureId, request);
    }

    @DeleteMapping("/{campaignId}/backgrounds/{backgroundId}/features/{featureId}")
    public ResponseEntity<?> removeFeature(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("backgroundId") Long backgroundId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId) {
        return backgroundService.removeFeature(campaignId, userId, backgroundId, featureId);
    }

    @PostMapping("/{campaignId}/backgrounds/{backgroundId}/features/{choiceId}/options")
    public ResponseEntity<?> addOption(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("backgroundId") Long backgroundId,
            @PathVariable("choiceId") Long choiceId,
            @RequestParam("userId") Long userId,
            @RequestBody OptionRequestDTO request) {
        return backgroundService.addOption(campaignId, userId, backgroundId, choiceId, request);
    }

    @PostMapping("/{campaignId}/backgrounds/{backgroundId}/features/{featureId}/actions")
    public ResponseEntity<?> addAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("backgroundId") Long backgroundId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId,
            @RequestBody ActionRequestDTO request) {
        return backgroundService.addAction(campaignId, userId, backgroundId, featureId, request);
    }

    @PutMapping("/{campaignId}/backgrounds/{backgroundId}/features/{featureId}/actions/{actionId}")
    public ResponseEntity<?> editAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("backgroundId") Long backgroundId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("actionId") Long actionId,
            @RequestParam("userId") Long userId,
            @RequestBody ActionRequestDTO request) {
        return backgroundService.editAction(campaignId, userId, backgroundId, featureId, actionId, request);
    }

    @DeleteMapping("/{campaignId}/backgrounds/{backgroundId}/features/{featureId}/actions/{actionId}")
    public ResponseEntity<?> removeAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("backgroundId") Long backgroundId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("actionId") Long actionId,
            @RequestParam("userId") Long userId) {
        return backgroundService.removeAction(campaignId, userId, backgroundId, featureId, actionId);
    }

    @PostMapping("/{campaignId}/backgrounds/{backgroundId}/features/{featureId}/passives")
    public ResponseEntity<?> addPassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("backgroundId") Long backgroundId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId,
            @RequestBody PassiveRequestDTO request) {
        return backgroundService.addPassive(campaignId, userId, backgroundId, featureId, request);
    }

    @PutMapping("/{campaignId}/backgrounds/{backgroundId}/features/{featureId}/passives/{passiveId}")
    public ResponseEntity<?> editPassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("backgroundId") Long backgroundId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId,
            @RequestBody PassiveRequestDTO request) {
        return backgroundService.editPassive(campaignId, userId, backgroundId, featureId, passiveId, request);
    }

    @DeleteMapping("/{campaignId}/backgrounds/{backgroundId}/features/{featureId}/passives/{passiveId}")
    public ResponseEntity<?> removePassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("backgroundId") Long backgroundId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId) {
        return backgroundService.removePassive(campaignId, userId, backgroundId, featureId, passiveId);
    }

    @PostMapping("/{campaignId}/backgrounds/{backgroundId}/features/{featureId}/passives/{passiveId}/effects")
    public ResponseEntity<?> addEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("backgroundId") Long backgroundId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId,
            @RequestBody EffectRequestDTO request) {
        return backgroundService.addEffect(campaignId, userId, backgroundId, featureId, passiveId, request);
    }

    @PutMapping("/{campaignId}/backgrounds/{backgroundId}/features/{featureId}/passives/{passiveId}/effects/{effectType}/{effectId}")
    public ResponseEntity<?> editEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("backgroundId") Long backgroundId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @PathVariable("effectType") String effectType,
            @PathVariable("effectId") Long effectId,
            @RequestParam("userId") Long userId,
            @RequestBody EffectRequestDTO request) {
        return backgroundService.editEffect(campaignId, userId, backgroundId, featureId, passiveId, effectType,
                effectId, request);
    }

    @DeleteMapping("/{campaignId}/backgrounds/{backgroundId}/features/{featureId}/passives/{passiveId}/effects/{effectType}/{effectId}")
    public ResponseEntity<?> removeEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("backgroundId") Long backgroundId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @PathVariable("effectType") String effectType,
            @PathVariable("effectId") Long effectId,
            @RequestParam("userId") Long userId) {
        return backgroundService.removeEffect(campaignId, userId, backgroundId, featureId, passiveId, effectType,
                effectId);
    }
}
