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
import org.wolvitor.Classes.services.SpeciesService;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.dtos.Species.SpeciesRequestDTO;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class SpeciesController {

    private final SpeciesService speciesService;

    @GetMapping("/{campaignId}/species")
    public ResponseEntity<?> listTree(@PathVariable("campaignId") Long campaignId,
                                      @RequestParam("userId") Long userId) {
        return speciesService.listTree(campaignId, userId);
    }

    @GetMapping("/{campaignId}/species/{speciesId}")
    public ResponseEntity<?> getSpecies(@PathVariable("campaignId") Long campaignId,
                                        @PathVariable("speciesId") Long speciesId,
                                        @RequestParam("userId") Long userId) {
        return speciesService.getSpecies(campaignId, userId, speciesId);
    }

    @PostMapping("/{campaignId}/species")
    public ResponseEntity<?> createSpecies(@PathVariable("campaignId") Long campaignId,
                                           @RequestParam("userId") Long userId,
                                           @RequestBody SpeciesRequestDTO request) {
        return speciesService.createSpecies(campaignId, userId, request);
    }

    // A full replace (A5); parentId in the body is ignored.
    @PutMapping("/{campaignId}/species/{speciesId}")
    public ResponseEntity<?> updateSpecies(@PathVariable("campaignId") Long campaignId,
                                           @PathVariable("speciesId") Long speciesId,
                                           @RequestParam("userId") Long userId,
                                           @RequestBody SpeciesRequestDTO request) {
        return speciesService.updateSpecies(campaignId, userId, speciesId, request);
    }

    @DeleteMapping("/{campaignId}/species/{speciesId}")
    public ResponseEntity<?> deleteSpecies(@PathVariable("campaignId") Long campaignId,
                                           @PathVariable("speciesId") Long speciesId,
                                           @RequestParam("userId") Long userId) {
        return speciesService.deleteSpecies(campaignId, userId, speciesId);
    }

    // The species' own feature tree: SubclassController's routes one for one.

    @PostMapping("/{campaignId}/species/{speciesId}/features")
    public ResponseEntity<?> addFeature(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("speciesId") Long speciesId,
            @RequestParam("userId") Long userId,
            @RequestBody FeatureRequestDTO request) {
        return speciesService.addFeature(campaignId, userId, speciesId, request);
    }

    @PutMapping("/{campaignId}/species/{speciesId}/features/{featureId}")
    public ResponseEntity<?> editFeature(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("speciesId") Long speciesId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId,
            @RequestBody FeatureRequestDTO request) {
        return speciesService.editFeature(campaignId, userId, speciesId, featureId, request);
    }

    @DeleteMapping("/{campaignId}/species/{speciesId}/features/{featureId}")
    public ResponseEntity<?> removeFeature(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("speciesId") Long speciesId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId) {
        return speciesService.removeFeature(campaignId, userId, speciesId, featureId);
    }

    @PostMapping("/{campaignId}/species/{speciesId}/features/{choiceId}/options")
    public ResponseEntity<?> addOption(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("speciesId") Long speciesId,
            @PathVariable("choiceId") Long choiceId,
            @RequestParam("userId") Long userId,
            @RequestBody OptionRequestDTO request) {
        return speciesService.addOption(campaignId, userId, speciesId, choiceId, request);
    }

    @PostMapping("/{campaignId}/species/{speciesId}/features/{featureId}/actions")
    public ResponseEntity<?> addAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("speciesId") Long speciesId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId,
            @RequestBody ActionRequestDTO request) {
        return speciesService.addAction(campaignId, userId, speciesId, featureId, request);
    }

    @PutMapping("/{campaignId}/species/{speciesId}/features/{featureId}/actions/{actionId}")
    public ResponseEntity<?> editAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("speciesId") Long speciesId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("actionId") Long actionId,
            @RequestParam("userId") Long userId,
            @RequestBody ActionRequestDTO request) {
        return speciesService.editAction(campaignId, userId, speciesId, featureId, actionId, request);
    }

    @DeleteMapping("/{campaignId}/species/{speciesId}/features/{featureId}/actions/{actionId}")
    public ResponseEntity<?> removeAction(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("speciesId") Long speciesId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("actionId") Long actionId,
            @RequestParam("userId") Long userId) {
        return speciesService.removeAction(campaignId, userId, speciesId, featureId, actionId);
    }

    @PostMapping("/{campaignId}/species/{speciesId}/features/{featureId}/passives")
    public ResponseEntity<?> addPassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("speciesId") Long speciesId,
            @PathVariable("featureId") Long featureId,
            @RequestParam("userId") Long userId,
            @RequestBody PassiveRequestDTO request) {
        return speciesService.addPassive(campaignId, userId, speciesId, featureId, request);
    }

    @PutMapping("/{campaignId}/species/{speciesId}/features/{featureId}/passives/{passiveId}")
    public ResponseEntity<?> editPassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("speciesId") Long speciesId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId,
            @RequestBody PassiveRequestDTO request) {
        return speciesService.editPassive(campaignId, userId, speciesId, featureId, passiveId, request);
    }

    @DeleteMapping("/{campaignId}/species/{speciesId}/features/{featureId}/passives/{passiveId}")
    public ResponseEntity<?> removePassive(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("speciesId") Long speciesId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId) {
        return speciesService.removePassive(campaignId, userId, speciesId, featureId, passiveId);
    }

    @PostMapping("/{campaignId}/species/{speciesId}/features/{featureId}/passives/{passiveId}/effects")
    public ResponseEntity<?> addEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("speciesId") Long speciesId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @RequestParam("userId") Long userId,
            @RequestBody EffectRequestDTO request) {
        return speciesService.addEffect(campaignId, userId, speciesId, featureId, passiveId, request);
    }

    @PutMapping("/{campaignId}/species/{speciesId}/features/{featureId}/passives/{passiveId}/effects/{effectType}/{effectId}")
    public ResponseEntity<?> editEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("speciesId") Long speciesId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @PathVariable("effectType") String effectType,
            @PathVariable("effectId") Long effectId,
            @RequestParam("userId") Long userId,
            @RequestBody EffectRequestDTO request) {
        return speciesService.editEffect(campaignId, userId, speciesId, featureId, passiveId, effectType, effectId, request);
    }

    @DeleteMapping("/{campaignId}/species/{speciesId}/features/{featureId}/passives/{passiveId}/effects/{effectType}/{effectId}")
    public ResponseEntity<?> removeEffect(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("speciesId") Long speciesId,
            @PathVariable("featureId") Long featureId,
            @PathVariable("passiveId") Long passiveId,
            @PathVariable("effectType") String effectType,
            @PathVariable("effectId") Long effectId,
            @RequestParam("userId") Long userId) {
        return speciesService.removeEffect(campaignId, userId, speciesId, featureId, passiveId, effectType, effectId);
    }
}
